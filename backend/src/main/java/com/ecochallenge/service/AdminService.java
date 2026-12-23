package com.ecochallenge.service;

import com.ecochallenge.repository.AdminRepository;
import com.ecochallenge.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class AdminService {
    private final AdminRepository repo;
    private final AuditLogRepository auditLogRepository;

    public AdminService(AdminRepository repo, AuditLogRepository auditLogRepository) {
        this.repo = repo;
        this.auditLogRepository = auditLogRepository;
    }

    public Map<String, Object> dashboard() { return repo.dashboard(); }

    public Map<String, Object> analytics(String period) {
        String p = period == null ? "all" : period.toLowerCase();
        if (!List.of("all", "week", "month").contains(p)) p = "all";
        return repo.analytics(p);
    }

    public List<Map<String, Object>> audit(int limit, String q, String entity) {
        return auditLogRepository.findRecent(Math.max(1, Math.min(limit, 1000)), q, entity);
    }
}
