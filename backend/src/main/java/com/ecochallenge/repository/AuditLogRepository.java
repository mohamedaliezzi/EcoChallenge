package com.ecochallenge.repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public class AuditLogRepository {
    private final JdbcTemplate jdbc;
    public AuditLogRepository(JdbcTemplate jdbc){ this.jdbc=jdbc; }
    public void log(Long actorId, String action, String entityType, Long entityId, String details){
        jdbc.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,details) VALUES(?,?,?,?,?)",
                actorId, action, entityType, entityId, details);
    }
    public List<Map<String,Object>> findRecent(int limit){
        return jdbc.queryForList("SELECT a.*, u.full_name as actor_name FROM audit_logs a LEFT JOIN users u ON u.id=a.actor_id ORDER BY a.created_at DESC LIMIT ?", limit);
    }
}
