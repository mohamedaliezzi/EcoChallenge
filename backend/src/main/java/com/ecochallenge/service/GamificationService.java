package com.ecochallenge.service;

import com.ecochallenge.dto.request.ChallengeImpactRequest;
import com.ecochallenge.dto.request.ImpactFactorRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.ChallengeRepository;
import com.ecochallenge.repository.GamificationRepository;
import com.ecochallenge.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** LOT 3 : gamification (XP, niveaux, badges, séries), statistiques et impact écologique documenté. */
@Service
public class GamificationService {
    private final GamificationRepository repo;
    private final ChallengeRepository challengeRepository;
    private final NotificationRepository notificationRepository;
    private final MissionService missionService;

    public GamificationService(GamificationRepository repo, ChallengeRepository challengeRepository,
                               NotificationRepository notificationRepository, MissionService missionService) {
        this.repo = repo;
        this.challengeRepository = challengeRepository;
        this.notificationRepository = notificationRepository;
        this.missionService = missionService;
    }

    public Map<String, Object> progression(Long userId) { return repo.progression(userId); }
    public List<Map<String, Object>> xpHistory(Long userId) { return repo.xpHistory(userId); }
    public List<Map<String, Object>> badgesCatalog() { return repo.badgesCatalog(); }
    public List<Map<String, Object>> myBadges(Long userId) { return repo.userBadges(userId); }
    public Map<String, Object> streak(Long userId) { return repo.streak(userId); }
    public Map<String, Object> personalStats(Long userId) { return repo.personalStats(userId); }

    public List<Map<String, Object>> impactFactors() { return repo.impactFactors(); }
    public List<Map<String, Object>> impactHistory(Long userId) { return repo.impactHistory(userId); }
    public Map<String, Object> impactSummary(Long userId) { return repo.impactSummary(userId); }

    /** Appelé après approbation : XP, série, badges et impact (uniquement si facteur documenté). */
    @Transactional
    public void onParticipationApproved(Long userId, Long participationId, Long challengeId, int points) {
        repo.initializeUser(userId);
        String xpRef = "XP:" + participationId + ":APPROVE";
        if (repo.awardXp(userId, participationId, points, xpRef, "Participation approuvée")) {
            notificationRepository.create(userId, "XP_EARNED", "Expérience gagnée",
                    "+" + points + " XP pour votre participation #" + participationId,
                    "/participations/" + participationId);
        }
        repo.touchStreak(userId, LocalDate.now());
        evaluateBadges(userId);
        computeImpact(userId, participationId, challengeId);
        missionService.recomputeForUser(userId);
    }

    private void evaluateBadges(Long userId) {
        Map<String, Object> progress = repo.progression(userId);
        int level = ((Number) progress.getOrDefault("level", 1)).intValue();
        for (Map<String, Object> badge : repo.badgeDefinitions()) {
            String type = String.valueOf(badge.get("criteria_type"));
            int threshold = ((Number) badge.get("criteria_value")).intValue();
            boolean earned = switch (type) {
                case "APPROVED_COUNT" -> ((Number) repo.personalStats(userId).getOrDefault("approvedParticipations", 0)).intValue() >= threshold;
                case "POINTS" -> ((Number) repo.personalStats(userId).getOrDefault("points", 0)).intValue() >= threshold;
                case "LEVEL" -> level >= threshold;
                default -> false;
            };
            if (earned) {
                long badgeId = ((Number) badge.get("id")).longValue();
                String ref = "BADGE:" + userId + ":" + badge.get("code");
                if (repo.awardBadge(userId, badgeId, ref)) {
                    notificationRepository.create(userId, "BADGE_EARNED", "Badge débloqué",
                            "Vous avez obtenu le badge « " + badge.get("name") + " »", "/profile");
                }
            }
        }
    }

    /** N'enregistre un impact que si une valeur ET une source documentée existent, avec snapshot versionné. */
    private void computeImpact(Long userId, Long participationId, Long challengeId) {
        Map<String, Object> config = repo.challengeImpactConfig(challengeId);
        if (config == null) return;
        Object valueObj = config.get("factor_value");
        Object source = config.get("source");
        if (valueObj == null || source == null || "NOT_DOCUMENTED".equals(String.valueOf(source))) return;
        BigDecimal factor = new BigDecimal(String.valueOf(valueObj));
        BigDecimal quantity = new BigDecimal(String.valueOf(config.get("quantity")));
        BigDecimal value = factor.multiply(quantity).setScale(4, RoundingMode.HALF_UP);
        long factorId = ((Number) config.get("factor_id")).longValue();
        int version = ((Number) config.get("version")).intValue();
        repo.recordImpact(userId, participationId, factorId,
                String.valueOf(config.get("factor_code")),
                String.valueOf(config.getOrDefault("label", "")),
                String.valueOf(config.getOrDefault("unit", "")),
                factor, version, String.valueOf(source), quantity, value);
    }

    @Transactional
    public Map<String, Object> setFactorValue(String code, ImpactFactorRequest req) {
        if (req.getSource() == null || req.getSource().isBlank() || "NOT_DOCUMENTED".equalsIgnoreCase(req.getSource().trim())) {
            throw new BadRequestException("A documented source is required for an impact factor");
        }
        if (!repo.setFactorValue(code, req.getValue(), req.getSource().trim())) throw new NotFoundException("Impact factor not found");
        return repo.impactFactors().stream().filter(f -> code.equals(f.get("code"))).findFirst().orElseThrow();
    }

    @Transactional
    public Map<String, Object> setChallengeImpact(Long challengeId, ChallengeImpactRequest req) {
        challengeRepository.findById(challengeId).orElseThrow(() -> new NotFoundException("Challenge not found"));
        boolean factorsExist = repo.impactFactors().stream().anyMatch(f -> req.getFactorCode().equals(f.get("code")));
        if (!factorsExist) throw new BadRequestException("Unknown impact factor");
        if (!repo.setChallengeImpact(challengeId, req.getFactorCode(), req.getQuantity())) {
            throw new BadRequestException("Impact configuration could not be saved");
        }
        return repo.challengeImpactConfig(challengeId);
    }

    public Map<String, Object> challengeImpact(Long challengeId) {
        Map<String, Object> config = repo.challengeImpactConfig(challengeId);
        if (config == null) throw new NotFoundException("No impact configuration for this challenge");
        return config;
    }
}
