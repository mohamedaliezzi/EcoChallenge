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
public class TeamInvitationRepository {
    private final JdbcTemplate jdbc;
    public TeamInvitationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long create(long teamId, long inviterId, long inviteeId) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO team_invitations(team_id,inviter_id,invitee_id,status) VALUES(?,?,?,'PENDING')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, teamId); ps.setLong(2, inviterId); ps.setLong(3, inviteeId);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT ti.*, t.name as team_name, u.full_name as invitee_name " +
                "FROM team_invitations ti JOIN teams t ON t.id=ti.team_id JOIN users u ON u.id=ti.invitee_id " +
                "WHERE ti.id=?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Map<String, Object>> forTeam(long teamId) {
        return jdbc.queryForList(
                "SELECT ti.id, ti.status, ti.created_at, ti.responded_at, inv.full_name as inviter_name, u.full_name as invitee_name " +
                "FROM team_invitations ti JOIN users inv ON inv.id=ti.inviter_id JOIN users u ON u.id=ti.invitee_id " +
                "WHERE ti.team_id=? ORDER BY ti.created_at DESC, ti.id DESC", teamId);
    }

    public List<Map<String, Object>> mine(long userId) {
        return jdbc.queryForList(
                "SELECT ti.id, ti.team_id, t.name as team_name, ti.inviter_id, inv.full_name as inviter_name, " +
                "ti.status, ti.created_at, ti.responded_at " +
                "FROM team_invitations ti JOIN teams t ON t.id=ti.team_id JOIN users inv ON inv.id=ti.inviter_id " +
                "WHERE ti.invitee_id=? ORDER BY ti.created_at DESC, ti.id DESC", userId);
    }

    public boolean respond(long id, long inviteeId, String status) {
        return jdbc.update("UPDATE team_invitations SET status=?, responded_at=NOW() " +
                        "WHERE id=? AND invitee_id=? AND status='PENDING'",
                status, id, inviteeId) == 1;
    }
}
