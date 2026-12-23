package com.ecochallenge.service;

import com.ecochallenge.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

/** Trace une action d'administration au nom de l'utilisateur connecté. */
@Service
public class AuditService {
    private static final int DETAILS_MAX = 500;
    private final AuditLogRepository repo;
    private final UserService userService;

    public AuditService(AuditLogRepository repo, UserService userService) {
        this.repo = repo;
        this.userService = userService;
    }

    public void record(String action, String entityType, Long entityId, String details) {
        String text = details == null || details.length() <= DETAILS_MAX ? details : details.substring(0, DETAILS_MAX);
        repo.log(userService.getCurrentEntity().getId(), action, entityType, entityId, text);
    }
}
