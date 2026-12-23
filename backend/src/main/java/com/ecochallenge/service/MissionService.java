package com.ecochallenge.service;

import com.ecochallenge.dto.request.MissionRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.GamificationRepository;
import com.ecochallenge.repository.MissionRepository;
import com.ecochallenge.repository.NotificationRepository;
import com.ecochallenge.repository.PointRepository;
import com.ecochallenge.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** Missions temporaires : progression calculée serveur et récompenses attribuées une seule fois. */
@Service
public class MissionService {
    private final MissionRepository missionRepository;
    private final GamificationRepository gamificationRepository;
    private final PointRepository pointRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public MissionService(MissionRepository missionRepository, GamificationRepository gamificationRepository,
                          PointRepository pointRepository, NotificationRepository notificationRepository,
                          UserRepository userRepository) {
        this.missionRepository = missionRepository;
        this.gamificationRepository = gamificationRepository;
        this.pointRepository = pointRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Map<String, Object> create(MissionRequest req) {
        if (req.getStartDate() != null && req.getEndDate() != null && req.getEndDate().isBefore(req.getStartDate())) {
            throw new BadRequestException("endDate must be on or after startDate");
        }
        if ("CATEGORY_PARTICIPATIONS".equals(req.getMissionType()) && req.getCategoryId() == null) {
            throw new BadRequestException("categoryId is required for CATEGORY_PARTICIPATIONS");
        }
        if (missionRepository.findByCode(req.getCode().trim()) != null) {
            throw new BadRequestException("Mission code already in use");
        }
        long id;
        try {
            id = missionRepository.create(req);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Mission could not be created");
        }
        return withStatus(missionRepository.findById(id));
    }

    public List<Map<String, Object>> list() {
        return missionRepository.findAll().stream().map(this::withStatus).toList();
    }

    public Map<String, Object> get(long id) {
        Map<String, Object> mission = missionRepository.findById(id);
        if (mission == null) throw new NotFoundException("Mission not found");
        return withStatus(mission);
    }

    @Transactional
    public Map<String, Object> setActive(long id, boolean active) {
        if (!missionRepository.setActive(id, active)) throw new NotFoundException("Mission not found");
        return withStatus(missionRepository.findById(id));
    }

    /** Statut calculé à partir de la fenêtre de dates et du drapeau actif. */
    private Map<String, Object> withStatus(Map<String, Object> mission) {
        Map<String, Object> m = new LinkedHashMap<>(mission);
        LocalDate today = LocalDate.now();
        LocalDate start = toDate(mission.get("start_date"));
        LocalDate end = toDate(mission.get("end_date"));
        String status;
        if (!Boolean.TRUE.equals(mission.get("active"))) status = "INACTIVE";
        else if (start != null && today.isBefore(start)) status = "UPCOMING";
        else if (end != null && today.isAfter(end)) status = "EXPIRED";
        else status = "ACTIVE";
        m.put("status", status);
        return m;
    }

    private LocalDate toDate(Object obj) {
        if (obj == null) return null;
        if (obj instanceof java.sql.Date d) return d.toLocalDate();
        return LocalDate.parse(String.valueOf(obj).substring(0, 10));
    }

    public List<Map<String, Object>> forUser(Long userId) {
        Map<Long, Map<String, Object>> byMission = new LinkedHashMap<>();
        for (Map<String, Object> row : missionRepository.userProgress(userId)) {
            byMission.put(((Number) row.get("mission_id")).longValue(), row);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> m : missionRepository.findAll()) {
            long id = ((Number) m.get("id")).longValue();
            Map<String, Object> row = new LinkedHashMap<>(m);
            Map<String, Object> progress = byMission.get(id);
            boolean completed = progress != null && progress.get("completed_at") != null;
            int current = completed
                    ? ((Number) m.get("target_value")).intValue()
                    : Math.min(((Number) m.get("target_value")).intValue(), missionRepository.computeProgress(userId, m));
            row.put("progress", current);
            row.put("completed", completed);
            row.put("completedAt", progress == null ? null : progress.get("completed_at"));
            row.put("status", withStatus(m).get("status"));
            result.add(row);
        }
        return result;
    }

    /** Recalcule la progression de toutes les missions actives et attribue les récompenses si l'objectif est atteint. */
    @Transactional
    public void recomputeForUser(Long userId) {
        gamificationRepository.initializeUser(userId);
        for (Map<String, Object> mission : missionRepository.activeMissions()) {
            long missionId = ((Number) mission.get("id")).longValue();
            int target = ((Number) mission.get("target_value")).intValue();
            int progress = Math.min(target, missionRepository.computeProgress(userId, mission));
            missionRepository.saveProgress(missionId, userId, progress);
            if (progress < target) continue;
            if (!missionRepository.markCompleted(missionId, userId)) continue;
            // Références globalement uniques en base : elles doivent identifier la mission ET le participant.
            String reference = "MISSION:" + missionId + ":USER:" + userId;
            String code = String.valueOf(mission.get("code"));
            String title = String.valueOf(mission.get("title"));
            int xp = ((Number) mission.getOrDefault("xp_reward", 0)).intValue();
            int points = ((Number) mission.getOrDefault("points_reward", 0)).intValue();
            if (xp > 0 && gamificationRepository.awardXp(userId, null, xp,
                    reference + ":XP", "Mission « " + code + " » accomplie")) {
                notificationRepository.create(userId, "MISSION_XP_EARNED", "Mission accomplie",
                        "+" + xp + " XP pour la mission « " + title + " »", "/missions");
            }
            if (points > 0 && pointRepository.award(userId, null, points,
                    reference + ":POINTS", "Mission « " + code + " » accomplie")) {
                userRepository.addPoints(userId, points);
                notificationRepository.create(userId, "MISSION_POINTS_EARNED", "Mission accomplie",
                        "+" + points + " points pour la mission « " + title + " »", "/missions");
            }
            Object badgeIdObj = mission.get("badge_id");
            if (badgeIdObj != null) {
                long badgeId = ((Number) badgeIdObj).longValue();
                if (gamificationRepository.awardBadge(userId, badgeId, reference + ":BADGE:" + badgeId)) {
                    notificationRepository.create(userId, "MISSION_BADGE_EARNED", "Badge de mission débloqué",
                            "Mission « " + title + " » accomplie", "/missions");
                }
            }
        }
    }
}
