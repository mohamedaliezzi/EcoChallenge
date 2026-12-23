package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

@Repository
public class TeamRepository {
    private final JdbcTemplate jdbc;
    public TeamRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList(
                "SELECT t.id, t.name, t.description, t.owner_id, u.full_name as owner_name, " +
                "(SELECT COUNT(*) FROM team_members tm WHERE tm.team_id=t.id) as members_count, " +
                "(SELECT COALESCE(SUM(u2.total_points),0) FROM team_members tm2 JOIN users u2 ON u2.id=tm2.user_id WHERE tm2.team_id=t.id) as points " +
                "FROM teams t JOIN users u ON u.id=t.owner_id ORDER BY points DESC, t.name");
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT t.id,t.name,t.description,t.owner_id,u.full_name as owner_name FROM teams t JOIN users u ON u.id=t.owner_id WHERE t.id=?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Map<String, Object>> members(Long teamId) {
        return jdbc.queryForList("SELECT u.id, u.full_name, u.city, u.total_points, tm.role FROM team_members tm " +
                "JOIN users u ON u.id=tm.user_id WHERE tm.team_id=? ORDER BY tm.role DESC, u.full_name", teamId);
    }

    public Long create(String name, String description, Long ownerId) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO teams(name,description,owner_id) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name); ps.setString(2, description); ps.setLong(3, ownerId); return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public void addMember(Long teamId, Long userId, String role) {
        jdbc.update("INSERT INTO team_members(team_id,user_id,role) VALUES(?,?,?)", teamId, userId, role);
    }

    public int membershipCount(Long userId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM team_members WHERE user_id=?", Integer.class, userId);
        return n == null ? 0 : n;
    }

    public String memberRole(Long teamId, Long userId) {
        List<String> rows = jdbc.queryForList("SELECT role FROM team_members WHERE team_id=? AND user_id=?", String.class, teamId, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Équipe du membre, ou null : un participant appartient à une seule équipe. */
    public Long teamIdOf(Long userId) {
        List<Long> rows = jdbc.queryForList("SELECT team_id FROM team_members WHERE user_id=?", Long.class, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int memberCount(Long teamId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM team_members WHERE team_id=?", Integer.class, teamId);
        return n == null ? 0 : n;
    }

    public int removeMember(Long teamId, Long userId) {
        return jdbc.update("DELETE FROM team_members WHERE team_id=? AND user_id=?", teamId, userId);
    }

    public int deleteTeam(Long teamId) {
        return jdbc.update("DELETE FROM teams WHERE id=?", teamId);
    }

    /** Classement des équipes calculé depuis point_transactions (source de vérité) avec filtre de période. */
    public String teamLeaderboardQuery(String period) {
        String dateFilter = switch (period) {
            case "week" -> " AND pt.created_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)";
            case "month" -> " AND pt.created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)";
            default -> "";
        };
        return "SELECT t.id as team_id, t.name, COALESCE(SUM(pt.amount),0) as points, " +
                "COUNT(DISTINCT tm.user_id) as members " +
                "FROM teams t LEFT JOIN team_members tm ON tm.team_id=t.id " +
                "LEFT JOIN point_transactions pt ON pt.user_id=tm.user_id AND pt.type='EARN'" + dateFilter + " " +
                "GROUP BY t.id, t.name";
    }

    public List<Map<String, Object>> teamLeaderboard(String period) {
        return jdbc.queryForList(teamLeaderboardQuery(period) + " ORDER BY points DESC, t.name ASC");
    }
}
