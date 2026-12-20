package com.ecochallenge.controller;
import com.ecochallenge.repository.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final JdbcTemplate jdbc;
    private final AuditLogRepository auditLogRepository;
    public AdminController(JdbcTemplate jdbc, AuditLogRepository auditLogRepository){ this.jdbc=jdbc; this.auditLogRepository=auditLogRepository; }

    @GetMapping("/dashboard")
    public Map<String,Object> dashboard(){
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("users", jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
        m.put("challenges", jdbc.queryForObject("SELECT COUNT(*) FROM challenges", Integer.class));
        m.put("participations", jdbc.queryForObject("SELECT COUNT(*) FROM participations", Integer.class));
        m.put("pendingParticipations", jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE status='PENDING'", Integer.class));
        m.put("approvedParticipations", jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE status='APPROVED'", Integer.class));
        m.put("rejectedParticipations", jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE status='REJECTED'", Integer.class));
        m.put("pointsDistributed", jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM point_transactions WHERE type='EARN'", Integer.class));
        m.put("byCategory", jdbc.queryForList("SELECT c.name as category, COUNT(p.id) as participations FROM categories c LEFT JOIN challenges ch ON ch.category_id=c.id LEFT JOIN participations p ON p.challenge_id=ch.id GROUP BY c.id,c.name ORDER BY participations DESC"));
        m.put("recentParticipations", jdbc.queryForList("SELECT p.id,p.status,p.submitted_at,u.full_name as user_name,ch.title as challenge_title FROM participations p JOIN users u ON u.id=p.user_id JOIN challenges ch ON ch.id=p.challenge_id ORDER BY p.submitted_at DESC LIMIT 10"));
        return m;
    }

    @GetMapping("/audit-logs")
    public List<Map<String,Object>> audit(){ return auditLogRepository.findRecent(200); }
}
