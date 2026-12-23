package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class AdminRepository {
    private final JdbcTemplate jdbc;
    public AdminRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<String, Object> dashboard() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("users", count("SELECT COUNT(*) FROM users"));
        m.put("challenges", count("SELECT COUNT(*) FROM challenges"));
        m.put("participations", count("SELECT COUNT(*) FROM participations"));
        m.put("pendingParticipations", count("SELECT COUNT(*) FROM participations WHERE status='PENDING'"));
        m.put("approvedParticipations", count("SELECT COUNT(*) FROM participations WHERE status='APPROVED'"));
        m.put("rejectedParticipations", count("SELECT COUNT(*) FROM participations WHERE status='REJECTED'"));
        m.put("pointsDistributed", count("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE type='EARN'"));
        m.put("byCategory", jdbc.queryForList("SELECT c.name as category, COUNT(p.id) as participations FROM categories c " +
                "LEFT JOIN challenges ch ON ch.category_id=c.id LEFT JOIN participations p ON p.challenge_id=ch.id " +
                "GROUP BY c.id,c.name ORDER BY participations DESC"));
        m.put("recentParticipations", jdbc.queryForList("SELECT p.id,p.status,p.submitted_at,u.full_name as user_name,ch.title as challenge_title " +
                "FROM participations p JOIN users u ON u.id=p.user_id JOIN challenges ch ON ch.id=p.challenge_id " +
                "ORDER BY p.submitted_at DESC LIMIT 10"));
        return m;
    }

    public Map<String, Object> analytics(String period) {
        String filter = "week".equals(period) ? "AND created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)"
                : "month".equals(period) ? "AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)" : "";
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("period", period == null ? "all" : period);
        m.put("submissions", count("SELECT COUNT(*) FROM participations WHERE 1=1 " + filter.replace("created_at", "submitted_at")));
        m.put("approvalRate", jdbc.queryForObject("SELECT COALESCE(ROUND(100.0 * SUM(status='APPROVED') / NULLIF(COUNT(*),0),1),0) FROM participations WHERE 1=1 "
                + filter.replace("created_at", "submitted_at"), java.math.BigDecimal.class));
        m.put("pointsEarned", count("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE type='EARN' " + filter));
        m.put("activeUsers", count("SELECT COUNT(DISTINCT user_id) FROM participations WHERE 1=1 " + filter.replace("created_at", "submitted_at")));
        m.put("newUsers", count("SELECT COUNT(*) FROM users WHERE 1=1 " + filter));
        String submitted = filter.replace("created_at", "p.submitted_at");
        m.put("byCategory", jdbc.queryForList("SELECT c.name as category, COUNT(p.id) as participations, COALESCE(SUM(p.status='APPROVED'),0) as approved " +
                "FROM categories c JOIN challenges ch ON ch.category_id=c.id JOIN participations p ON p.challenge_id=ch.id WHERE 1=1 " + submitted +
                " GROUP BY c.id,c.name ORDER BY participations DESC, c.name"));
        m.put("topChallenges", jdbc.queryForList("SELECT ch.id, ch.title, COUNT(p.id) as participations, COALESCE(SUM(p.status='APPROVED'),0) as approved " +
                "FROM challenges ch JOIN participations p ON p.challenge_id=ch.id WHERE 1=1 " + submitted +
                " GROUP BY ch.id,ch.title ORDER BY participations DESC, ch.title LIMIT 5"));
        m.put("impact", jdbc.queryForList("SELECT factor_code as code, factor_label as label, factor_unit as unit, COUNT(*) as calculations, " +
                "SUM(value) as total_value FROM user_impact WHERE 1=1 " + filter.replace("created_at", "calculated_at") +
                " GROUP BY factor_code,factor_label,factor_unit ORDER BY factor_code"));
        m.put("timeline", timeline(period));
        m.put("byStatus", jdbc.queryForList("SELECT status, COUNT(*) as total FROM participations WHERE 1=1 "
                + filter.replace("created_at", "submitted_at") + " GROUP BY status"));
        return m;
    }

    /** Envois et validations par jour (7 ou 30 jours) ou par mois (12 mois). Les périodes sans activité sont complétées par le client. */
    private Map<String, Object> timeline(String period) {
        boolean monthly = !"week".equals(period) && !"month".equals(period);
        String format = monthly ? "%Y-%m" : "%Y-%m-%d";
        String since = monthly ? "DATE_SUB(DATE_FORMAT(CURDATE(),'%Y-%m-01'), INTERVAL 11 MONTH)"
                : "DATE_SUB(CURDATE(), INTERVAL " + ("week".equals(period) ? 6 : 29) + " DAY)";
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("unit", monthly ? "month" : "day");
        m.put("today", java.time.LocalDate.now().toString());
        m.put("submitted", jdbc.queryForList("SELECT DATE_FORMAT(submitted_at,'" + format + "') as bucket, COUNT(*) as total FROM participations " +
                "WHERE submitted_at >= " + since + " GROUP BY bucket ORDER BY bucket"));
        m.put("approved", jdbc.queryForList("SELECT DATE_FORMAT(reviewed_at,'" + format + "') as bucket, COUNT(*) as total FROM participations " +
                "WHERE status='APPROVED' AND reviewed_at >= " + since + " GROUP BY bucket ORDER BY bucket"));
        return m;
    }

    private int count(String sql) {
        Integer n = jdbc.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }
}
