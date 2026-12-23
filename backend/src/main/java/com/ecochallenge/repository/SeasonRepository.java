package com.ecochallenge.repository;

import com.ecochallenge.dto.request.SeasonRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

/** Saisons et classements calculés depuis les tables de vérité (point_transactions, user_xp_transactions). */
@Repository
public class SeasonRepository {
    private final JdbcTemplate jdbc;
    public SeasonRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long create(SeasonRequest req) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO seasons(code,name,description,start_date,end_date,active) VALUES(?,?,?,?,?,TRUE)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, req.getCode().trim());
            ps.setString(2, req.getName().trim());
            ps.setString(3, req.getDescription());
            ps.setDate(4, Date.valueOf(req.getStartDate()));
            ps.setDate(5, Date.valueOf(req.getEndDate()));
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public List<Map<String, Object>> findAll() {
        return jdbc.queryForList("SELECT * FROM seasons ORDER BY start_date DESC, id DESC");
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM seasons WHERE id=?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Recalcule et remplace le classement de la saison de façon idempotente, sans données fictives. */
    public void refreshRanking(long seasonId) {
        jdbc.update("DELETE FROM season_rankings WHERE season_id=?", seasonId);
        jdbc.update(
                "INSERT INTO season_rankings(season_id,user_id,points,xp,rank_position,calculated_at) " +
                "SELECT ?, c.user_id, c.points, c.xp, " +
                "ROW_NUMBER() OVER (ORDER BY c.points DESC, c.xp DESC, c.user_id ASC), NOW() " +
                "FROM (SELECT u.id AS user_id, " +
                "COALESCE((SELECT SUM(pt.amount) FROM point_transactions pt WHERE pt.user_id=u.id AND pt.type='EARN' " +
                "AND pt.created_at >= s.start_date AND pt.created_at < DATE_ADD(s.end_date, INTERVAL 1 DAY)),0) AS points, " +
                "COALESCE((SELECT SUM(xp.amount) FROM user_xp_transactions xp WHERE xp.user_id=u.id " +
                "AND xp.created_at >= s.start_date AND xp.created_at < DATE_ADD(s.end_date, INTERVAL 1 DAY)),0) AS xp " +
                "FROM seasons s CROSS JOIN users u WHERE s.id=?) c",
                seasonId, seasonId);
    }

    /** Classement : seules les données autorisées sont exposées (aucun email ni hash). */
    public List<Map<String, Object>> ranking(long seasonId) {
        return jdbc.queryForList(
                "SELECT sr.rank_position, sr.user_id, u.full_name, u.city, sr.points, sr.xp, sr.calculated_at " +
                "FROM season_rankings sr JOIN users u ON u.id=sr.user_id WHERE sr.season_id=? " +
                "ORDER BY sr.rank_position ASC", seasonId);
    }
}
