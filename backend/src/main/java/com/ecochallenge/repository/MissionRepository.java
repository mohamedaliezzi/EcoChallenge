package com.ecochallenge.repository;

import com.ecochallenge.dto.request.MissionRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Map;

/** Persistance des missions et de la progression calculée exclusivement côté serveur. */
@Repository
public class MissionRepository {
    private final JdbcTemplate jdbc;
    public MissionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long create(MissionRequest req) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO missions(code,title,description,mission_type,category_id,target_value," +
                    "xp_reward,points_reward,badge_id,start_date,end_date,active) VALUES(?,?,?,?,?,?,?,?,?,?,?,TRUE)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setString(1, req.getCode().trim());
            ps.setString(2, req.getTitle().trim());
            ps.setString(3, req.getDescription().trim());
            ps.setString(4, req.getMissionType());
            ps.setObject(5, req.getCategoryId());
            ps.setInt(6, req.getTargetValue());
            ps.setInt(7, req.getXpReward());
            ps.setInt(8, req.getPointsReward());
            ps.setObject(9, req.getBadgeId());
            ps.setDate(10, req.getStartDate() == null ? null : Date.valueOf(req.getStartDate()));
            ps.setDate(11, req.getEndDate() == null ? null : Date.valueOf(req.getEndDate()));
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public boolean setActive(long missionId, boolean active) {
        return jdbc.update("UPDATE missions SET active=? WHERE id=?", active, missionId) > 0;
    }

    public List<Map<String, Object>> findAll() {
        return jdbc.queryForList("SELECT * FROM missions ORDER BY id");
    }

    public Map<String, Object> findById(long missionId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM missions WHERE id=?", missionId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findByCode(String code) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM missions WHERE code=?", code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Map<String, Object>> activeMissions() {
        return jdbc.queryForList("SELECT * FROM missions WHERE active=TRUE " +
                "AND (start_date IS NULL OR start_date <= CURDATE()) " +
                "AND (end_date IS NULL OR end_date >= CURDATE()) ORDER BY id");
    }

    /** Calcule la progression à partir des tables de vérité (jamais d'incrément client). */
    public int computeProgress(Long userId, Map<String, Object> mission) {
        String type = String.valueOf(mission.get("mission_type"));
        Object categoryId = mission.get("category_id");
        return switch (type) {
            case "APPROVED_PARTICIPATIONS" -> count("SELECT COUNT(*) FROM participations WHERE user_id=? AND status='APPROVED'", userId);
            case "CATEGORY_PARTICIPATIONS" -> count("SELECT COUNT(*) FROM participations p JOIN challenges c ON c.id=p.challenge_id " +
                    "WHERE p.user_id=? AND p.status='APPROVED' AND c.category_id=?", userId, categoryId);
            case "POINTS_EARNED" -> count("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE user_id=? AND type='EARN'", userId);
            case "XP_EARNED" -> {
                List<Integer> rows = jdbc.queryForList("SELECT COALESCE(xp_total,0) FROM user_levels WHERE user_id=?", Integer.class, userId);
                yield rows.isEmpty() ? 0 : rows.get(0);
            }
            case "STREAK_DAYS" -> {
                List<Integer> rows = jdbc.queryForList("SELECT COALESCE(longest_streak,0) FROM user_streaks WHERE user_id=?", Integer.class, userId);
                yield rows.isEmpty() ? 0 : rows.get(0);
            }
            default -> 0;
        };
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    public void saveProgress(long missionId, Long userId, int progress) {
        jdbc.update("INSERT INTO mission_progress(mission_id,user_id,progress) VALUES(?,?,?) " +
                        "ON DUPLICATE KEY UPDATE progress=VALUES(progress), updated_at=NOW()",
                missionId, userId, progress);
    }

    /** Attribution idempotente : une seule ligne peut passer de completed_at NULL à non-NULL. */
    public boolean markCompleted(long missionId, Long userId) {
        return jdbc.update("UPDATE mission_progress SET completed_at=NOW(), progress=GREATEST(progress, " +
                        "(SELECT target_value FROM missions WHERE id=?)) WHERE mission_id=? AND user_id=? AND completed_at IS NULL",
                missionId, missionId, userId) == 1;
    }

    public List<Map<String, Object>> userProgress(Long userId) {
        return jdbc.queryForList("SELECT mp.mission_id, mp.user_id, mp.progress, mp.completed_at, " +
                "m.code, m.title, m.description, m.mission_type, m.category_id, m.target_value, " +
                "m.xp_reward, m.points_reward, m.badge_id, m.start_date, m.end_date, m.active " +
                "FROM mission_progress mp JOIN missions m ON m.id=mp.mission_id WHERE mp.user_id=? ORDER BY mp.mission_id", userId);
    }

    public Map<String, Object> userProgressForMission(long missionId, Long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM mission_progress WHERE mission_id=? AND user_id=?", missionId, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }
}
