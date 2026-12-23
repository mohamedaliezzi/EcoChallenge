package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class RewardRepository {
    /** Récompense disponible aujourd'hui : bornes facultatives et incluses. */
    private static final String OPEN = "(available_from IS NULL OR available_from<=CURDATE()) AND (available_until IS NULL OR available_until>=CURDATE())";
    private final JdbcTemplate jdbc;
    public RewardRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> catalog() {
        return jdbc.queryForList("SELECT id,name,description,points_cost,stock,image_url,active,available_from,available_until,conditions,created_at FROM rewards WHERE active=TRUE AND " + OPEN + " ORDER BY points_cost ASC, id");
    }

    public List<Map<String, Object>> mine(Long userId) {
        return jdbc.queryForList("SELECT ur.id, ur.status, ur.points_spent, ur.created_at, r.id as reward_id, r.name as reward_name, r.description as reward_description " +
                "FROM reward_redemptions ur JOIN rewards r ON r.id=ur.reward_id WHERE ur.user_id=? ORDER BY ur.created_at DESC", userId);
    }

    public Map<String, Object> findReward(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM rewards WHERE id=?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int pointsBalance(Long userId) {
        Integer n = jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE user_id=?", Integer.class, userId);
        return n == null ? 0 : n;
    }

    /** Decrement atomique du stock : 0 si rupture ou reward inconnu. */
    public int decrementStock(Long rewardId) {
        return jdbc.update("UPDATE rewards SET stock=stock-1 WHERE id=? AND active=TRUE AND (stock IS NULL OR stock>0) AND " + OPEN, rewardId);
    }

    public Long createRedemption(Long userId, Long rewardId, int cost) {
        org.springframework.jdbc.support.KeyHolder kh = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO reward_redemptions(user_id,reward_id,points_spent,status) VALUES(?,?,?,'GRANTED')",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId); ps.setLong(2, rewardId); ps.setInt(3, cost); return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public List<Map<String, Object>> all() {
        return jdbc.queryForList("SELECT * FROM rewards ORDER BY id DESC");
    }

    public Long create(String name, String description, int pointsCost, Integer stock, String imageUrl, boolean active) {
        org.springframework.jdbc.support.KeyHolder kh = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO rewards(name,description,points_cost,stock,image_url,active) VALUES(?,?,?,?,?,?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name); ps.setString(2, description); ps.setInt(3, pointsCost);
            if (stock == null) ps.setNull(4, java.sql.Types.INTEGER); else ps.setInt(4, stock);
            ps.setString(5, imageUrl); ps.setBoolean(6, active); return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public int update(Long id, String name, String description, int pointsCost, Integer stock, String imageUrl, boolean active) {
        return jdbc.update("UPDATE rewards SET name=?,description=?,points_cost=?,stock=?,image_url=?,active=? WHERE id=?",
                name, description, pointsCost, stock, imageUrl, active, id);
    }

    public void setTerms(Long id, java.time.LocalDate from, java.time.LocalDate until, String conditions) {
        jdbc.update("UPDATE rewards SET available_from=?,available_until=?,conditions=? WHERE id=?", from, until, conditions, id);
    }

    /** Attributions récentes, pour le suivi par un administrateur. */
    public List<Map<String, Object>> redemptions() {
        return jdbc.queryForList("SELECT rr.id, rr.status, rr.points_spent, rr.created_at, r.id as reward_id, r.name as reward_name, " +
                "u.id as user_id, u.full_name as user_name FROM reward_redemptions rr JOIN rewards r ON r.id=rr.reward_id " +
                "JOIN users u ON u.id=rr.user_id ORDER BY rr.created_at DESC, rr.id DESC LIMIT 1000");
    }

    public int redemptionCount(Long rewardId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM reward_redemptions WHERE reward_id=?", Integer.class, rewardId);
        return n == null ? 0 : n;
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM rewards WHERE id=?", id);
    }
}
