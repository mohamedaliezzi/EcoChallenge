package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Données publiques du site vitrine : uniquement des agrégats et des référentiels, jamais de donnée personnelle. */
@Repository
public class PublicRepository {
    private final JdbcTemplate jdbc;

    public PublicRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("members", count("SELECT COUNT(*) FROM users WHERE enabled=TRUE"));
        m.put("openChallenges", count("SELECT COUNT(*) FROM challenges WHERE status='ACTIVE' AND CURDATE() BETWEEN start_date AND end_date"));
        m.put("validatedActions", count("SELECT COUNT(*) FROM participations WHERE status='APPROVED'"));
        m.put("teams", count("SELECT COUNT(*) FROM teams"));
        m.putAll(jdbc.queryForMap("SELECT DATE(MIN(reviewed_at)) as since, DATE(MAX(reviewed_at)) as until FROM participations WHERE status='APPROVED'"));
        m.put("byCategory", jdbc.queryForList("SELECT c.name, c.icon, COUNT(p.id) as actions FROM categories c JOIN challenges ch ON ch.category_id=c.id " +
                "JOIN participations p ON p.challenge_id=ch.id AND p.status='APPROVED' GROUP BY c.id,c.name,c.icon ORDER BY actions DESC, c.name"));
        m.put("impact", impact());
        return m;
    }

    /** Totaux figés au moment de chaque validation, groupés par facteur, version et source. */
    public List<Map<String, Object>> impact() {
        return jdbc.queryForList("SELECT factor_code as code, factor_label as label, factor_unit as unit, factor_value, factor_version, " +
                "factor_source as source, COUNT(*) as calculations, SUM(quantity) as total_quantity, SUM(value) as total_value, " +
                "DATE(MIN(calculated_at)) as since, DATE(MAX(calculated_at)) as until FROM user_impact " +
                "GROUP BY factor_code, factor_label, factor_unit, factor_value, factor_version, factor_source ORDER BY factor_code, factor_version");
    }

    public List<Map<String, Object>> teams() {
        return jdbc.queryForList("SELECT t.name, t.description, COUNT(tm.user_id) as members, " +
                "(SELECT COUNT(*) FROM participations p JOIN team_members m ON m.user_id=p.user_id WHERE m.team_id=t.id AND p.status='APPROVED') as actions " +
                "FROM teams t LEFT JOIN team_members tm ON tm.team_id=t.id GROUP BY t.id,t.name,t.description ORDER BY actions DESC, t.name LIMIT 24");
    }

    public List<Map<String, Object>> levels() {
        return jdbc.queryForList("SELECT level, xp_required, title FROM level_rules ORDER BY level");
    }

    public List<Map<String, Object>> badges() {
        return jdbc.queryForList("SELECT code, name, description, icon, criteria_type, criteria_value FROM badges WHERE active=TRUE ORDER BY id");
    }

    private int count(String sql) {
        Integer n = jdbc.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }
}
