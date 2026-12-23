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
    public List<Map<String,Object>> findRecent(int limit){ return findRecent(limit, null, null); }
    public List<Map<String,Object>> findRecent(int limit, String q, String entity){
        StringBuilder sql = new StringBuilder("SELECT a.*, u.full_name as actor_name FROM audit_logs a LEFT JOIN users u ON u.id=a.actor_id WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if(entity != null && !entity.isBlank()){ sql.append(" AND a.entity_type=?"); args.add(entity); }
        if(q != null && !q.isBlank()){
            sql.append(" AND (LOWER(u.full_name) LIKE ? OR LOWER(a.action) LIKE ? OR LOWER(a.details) LIKE ?)");
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%"; args.add(like); args.add(like); args.add(like);
        }
        args.add(limit);
        return jdbc.queryForList(sql + " ORDER BY a.created_at DESC, a.id DESC LIMIT ?", args.toArray());
    }
}
