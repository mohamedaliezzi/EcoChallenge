package com.ecochallenge.repository;
import com.ecochallenge.model.Notification;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
import java.sql.*; import java.util.*;

@Repository
public class NotificationRepository {
    private final JdbcTemplate jdbc;
    public NotificationRepository(JdbcTemplate jdbc){ this.jdbc=jdbc; }
    private final RowMapper<Notification> mapper = (rs,rn)->{
        Notification n=new Notification(); n.setId(rs.getLong("id")); n.setUserId(rs.getLong("user_id"));
        n.setType(rs.getString("type")); n.setTitle(rs.getString("title")); n.setMessage(rs.getString("message"));
        n.setLink(rs.getString("link")); n.setRead(rs.getBoolean("is_read"));
        Timestamp c=rs.getTimestamp("created_at"); if(c!=null) n.setCreatedAt(c.toLocalDateTime()); return n; };
    public void create(Long userId, String type, String title, String message, String link){
        jdbc.update("INSERT INTO notifications(user_id,type,title,message,link) VALUES(?,?,?,?,?)", userId,type,title,message,link);
    }
    /** Envoi groupé en une requête : comptes actifs ayant conservé les notifications dans l'application. */
    public int broadcast(String audience, Long targetId, String title, String message){
        String filter = switch (audience) {
            case "ALL" -> "";
            case "PARTICIPANT", "MODERATOR" -> " AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name=?)";
            case "TEAM" -> " AND EXISTS (SELECT 1 FROM team_members tm WHERE tm.user_id=u.id AND tm.team_id=?)";
            case "USER" -> " AND u.id=?";
            default -> throw new IllegalArgumentException("Unknown audience");
        };
        List<Object> args = new ArrayList<>(List.of(title, message));
        if(audience.equals("PARTICIPANT") || audience.equals("MODERATOR")) args.add(audience);
        else if(!audience.equals("ALL")) args.add(targetId);
        return jdbc.update("INSERT INTO notifications(user_id,type,title,message) SELECT u.id,'ANNOUNCEMENT',?,? FROM users u " +
                "LEFT JOIN user_notification_preferences p ON p.user_id=u.id " +
                "WHERE u.enabled=TRUE AND COALESCE(p.in_app_enabled,TRUE)=TRUE" + filter, args.toArray());
    }
    public List<Notification> findByUser(Long userId){ return jdbc.query("SELECT * FROM notifications WHERE user_id=? ORDER BY created_at DESC", mapper, userId); }
    public int markRead(Long id, Long userId){ return jdbc.update("UPDATE notifications SET is_read=TRUE WHERE id=? AND user_id=?", id, userId); }

    public List<Notification> history(Long userId, boolean unreadOnly){
        String sql = "SELECT * FROM notifications WHERE user_id=?" + (unreadOnly ? " AND is_read=FALSE" : "") + " ORDER BY created_at DESC LIMIT 500";
        return jdbc.query(sql, mapper, userId);
    }

    public int unreadCount(Long userId){
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id=? AND is_read=FALSE", Integer.class, userId);
        return n == null ? 0 : n;
    }
}
