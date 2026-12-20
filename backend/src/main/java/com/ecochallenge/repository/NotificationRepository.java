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
    public List<Notification> findByUser(Long userId){ return jdbc.query("SELECT * FROM notifications WHERE user_id=? ORDER BY created_at DESC", mapper, userId); }
    public int markRead(Long id, Long userId){ return jdbc.update("UPDATE notifications SET is_read=TRUE WHERE id=? AND user_id=?", id, userId); }
}
