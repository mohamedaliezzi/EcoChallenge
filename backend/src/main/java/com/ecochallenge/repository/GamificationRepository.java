package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Centralise tout le SQL des operations XP, niveaux, badges, series et impact. */
@Repository
public class GamificationRepository {
    private final JdbcTemplate jdbc;
    public GamificationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void initializeUser(Long userId) {
        jdbc.update("INSERT IGNORE INTO user_levels(user_id) VALUES(?)", userId);
        jdbc.update("INSERT IGNORE INTO user_streaks(user_id) VALUES(?)", userId);
    }

    public boolean awardXp(Long userId, Long participationId, int amount, String reference, String description) {
        int n = jdbc.update("INSERT IGNORE INTO user_xp_transactions(user_id,participation_id,amount,reference,description) VALUES(?,?,?,?,?)",
                userId, participationId, amount, reference, description);
        if (n == 0) return false;
        jdbc.update("UPDATE user_levels SET xp_total=xp_total+? WHERE user_id=?", amount, userId);
        jdbc.update("UPDATE user_levels SET level=(SELECT COALESCE(MAX(level),1) FROM level_rules WHERE xp_required<=xp_total) WHERE user_id=?", userId);
        return true;
    }

    public List<Map<String, Object>> xpHistory(Long userId) {
        return jdbc.queryForList("SELECT id, participation_id, amount, reference, description, created_at FROM user_xp_transactions WHERE user_id=? ORDER BY created_at DESC", userId);
    }

    public Map<String, Object> progression(Long userId) {
        initializeUser(userId);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT ul.xp_total, ul.level, lr.title, " +
                "(SELECT MIN(lr2.xp_required) FROM level_rules lr2 WHERE lr2.xp_required > ul.xp_total) as next_xp, " +
                "(SELECT lr3.title FROM level_rules lr3 WHERE lr3.xp_required > ul.xp_total ORDER BY lr3.xp_required LIMIT 1) as next_title " +
                "FROM user_levels ul LEFT JOIN level_rules lr ON lr.level=ul.level WHERE ul.user_id=?", userId);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    public List<Map<String, Object>> badgesCatalog() {
        return jdbc.queryForList("SELECT id, code, name, description, icon, criteria_type, criteria_value FROM badges WHERE active=TRUE ORDER BY id");
    }

    public List<Map<String, Object>> badgeDefinitions() {
        return jdbc.queryForList("SELECT id, code, name, criteria_type, criteria_value FROM badges WHERE active=TRUE ORDER BY id");
    }

    public List<Map<String, Object>> userBadges(Long userId) {
        return jdbc.queryForList("SELECT b.id, b.code, b.name, b.description, b.icon, ub.earned_at FROM user_badges ub JOIN badges b ON b.id=ub.badge_id WHERE ub.user_id=? ORDER BY ub.earned_at DESC", userId);
    }

    public boolean awardBadge(Long userId, Long badgeId, String reference) {
        return jdbc.update("INSERT IGNORE INTO user_badges(user_id,badge_id,reference) VALUES(?,?,?)", userId, badgeId, reference) > 0;
    }

    public void touchStreak(Long userId, LocalDate today) {
        initializeUser(userId);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT current_streak, longest_streak, last_activity_date FROM user_streaks WHERE user_id=?", userId);
        if (rows.isEmpty()) return;
        Map<String, Object> row = rows.get(0);
        Object lastObj = row.get("last_activity_date");
        int current = ((Number) row.get("current_streak")).intValue();
        int longest = ((Number) row.get("longest_streak")).intValue();
        LocalDate last = lastObj == null ? null : ((java.sql.Date) lastObj).toLocalDate();
        if (last == null || today.isAfter(last.plusDays(1))) current = 1;
        else if (today.isEqual(last)) return;
        else if (today.isEqual(last.plusDays(1))) current = current + 1;
        longest = Math.max(longest, current);
        jdbc.update("UPDATE user_streaks SET current_streak=?, longest_streak=?, last_activity_date=? WHERE user_id=?",
                current, longest, java.sql.Date.valueOf(today), userId);
    }

    public Map<String, Object> streak(Long userId) {
        initializeUser(userId);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT current_streak, longest_streak, last_activity_date FROM user_streaks WHERE user_id=?", userId);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    public Map<String, Object> personalStats(Long userId) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("approvedParticipations", jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE user_id=? AND status='APPROVED'", Integer.class, userId));
        m.put("pendingParticipations", jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE user_id=? AND status='PENDING'", Integer.class, userId));
        m.put("rejectedParticipations", jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE user_id=? AND status='REJECTED'", Integer.class, userId));
        m.put("points", jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE user_id=? AND type='EARN'", Integer.class, userId));
        List<Integer> xpRows = jdbc.queryForList("SELECT COALESCE(xp_total,0) AS xp FROM user_levels WHERE user_id=?", Integer.class, userId);
        m.put("xp", xpRows.isEmpty() ? 0 : xpRows.get(0));
        m.put("badges", jdbc.queryForObject("SELECT COUNT(*) FROM user_badges WHERE user_id=?", Integer.class, userId));
        m.put("favoriteChallenges", jdbc.queryForObject("SELECT COUNT(*) FROM favorites WHERE user_id=?", Integer.class, userId));
        m.put("favoriteCategories", jdbc.queryForList(
                "SELECT c.name, COUNT(*) as participations FROM participations p JOIN challenges ch ON ch.id=p.challenge_id " +
                "JOIN categories c ON c.id=ch.category_id WHERE p.user_id=? AND p.status='APPROVED' GROUP BY c.name ORDER BY participations DESC LIMIT 5", userId));
        return m;
    }

    public List<Map<String, Object>> impactFactors() {
        return jdbc.queryForList("SELECT id, code, label, unit, factor_value, source, version, active FROM impact_factors ORDER BY id");
    }

    public boolean setFactorValue(String code, BigDecimal value, String source) {
        return jdbc.update("UPDATE impact_factors SET factor_value=?, source=?, version=version+1, active=TRUE WHERE code=?", value, source, code) > 0;
    }

    public boolean setChallengeImpact(Long challengeId, String factorCode, BigDecimal quantity) {
        return jdbc.update("INSERT INTO challenge_impact_config(challenge_id,factor_code,quantity) VALUES(?,?,?) " +
                "ON DUPLICATE KEY UPDATE factor_code=VALUES(factor_code), quantity=VALUES(quantity)", challengeId, factorCode, quantity) > 0;
    }

    public Map<String, Object> challengeImpactConfig(Long challengeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT cic.factor_code, cic.quantity, f.id as factor_id, f.code, f.label, f.unit, " +
                "f.factor_value, f.source, f.version " +
                "FROM challenge_impact_config cic JOIN impact_factors f ON f.code=cic.factor_code WHERE cic.challenge_id=?", challengeId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Enregistre un calcul avec le snapshot complet du facteur utilisé au moment du calcul. */
    public boolean recordImpact(Long userId, Long participationId, Long factorId, String factorCode,
                                String factorLabel, String factorUnit, BigDecimal factorValue,
                                int factorVersion, String factorSource, BigDecimal quantity, BigDecimal value) {
        return jdbc.update("INSERT IGNORE INTO user_impact(user_id,participation_id,factor_id,factor_code,factor_label," +
                        "factor_unit,factor_value,factor_version,factor_source,quantity,value) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                userId, participationId, factorId, factorCode, factorLabel, factorUnit, factorValue,
                factorVersion, factorSource, quantity, value) > 0;
    }

    /** L'historique lit exclusivement les valeurs figées dans user_impact, jamais les facteurs courants. */
    public List<Map<String, Object>> impactHistory(Long userId) {
        return jdbc.queryForList("SELECT ui.id, ui.participation_id, ui.factor_code, ui.factor_label, ui.factor_unit, " +
                "ui.factor_value, ui.factor_version, ui.factor_source, ui.quantity, ui.value, ui.calculated_at " +
                "FROM user_impact ui WHERE ui.user_id=? ORDER BY ui.calculated_at DESC, ui.id DESC", userId);
    }

    public Map<String, Object> impactSummary(Long userId) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("calculated", jdbc.queryForObject("SELECT COUNT(*) FROM user_impact WHERE user_id=?", Integer.class, userId));
        m.put("byFactor", jdbc.queryForList("SELECT ui.factor_code as code, ui.factor_label as label, ui.factor_unit as unit, " +
                "MAX(ui.factor_version) as factor_version, SUM(ui.quantity) as total_quantity, SUM(ui.value) as total_value " +
                "FROM user_impact ui WHERE ui.user_id=? GROUP BY ui.factor_code, ui.factor_label, ui.factor_unit", userId));
        return m;
    }
}
