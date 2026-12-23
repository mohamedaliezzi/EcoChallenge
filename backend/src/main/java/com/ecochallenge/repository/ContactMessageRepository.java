package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class ContactMessageRepository {
    private final JdbcTemplate jdbc;

    public ContactMessageRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void create(String name, String email, String subject, String message) {
        jdbc.update("INSERT INTO contact_messages(name,email,subject,message) VALUES(?,?,?,?)", name, email, subject, message);
    }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList("SELECT c.id,c.name,c.email,c.subject,c.message,c.handled,c.handled_at,c.created_at,u.full_name as handled_by_name " +
                "FROM contact_messages c LEFT JOIN users u ON u.id=c.handled_by ORDER BY c.handled, c.created_at DESC, c.id DESC LIMIT 1000");
    }

    public int setHandled(long id, boolean handled, long actorId) {
        return handled
                ? jdbc.update("UPDATE contact_messages SET handled=TRUE,handled_by=?,handled_at=NOW() WHERE id=?", actorId, id)
                : jdbc.update("UPDATE contact_messages SET handled=FALSE,handled_by=NULL,handled_at=NULL WHERE id=?", id);
    }
}
