package com.ecochallenge.service;

import com.ecochallenge.dto.request.NotificationPreferencesRequest;
import com.ecochallenge.repository.NotificationPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Préférences de notification et consentement push (R12, §14.2).
 * La livraison push effective est une phase ultérieure : ce service ne simule aucun envoi.
 */
@Service
public class NotificationPreferenceService {
    private final NotificationPreferenceRepository repo;

    public NotificationPreferenceService(NotificationPreferenceRepository repo) { this.repo = repo; }

    public Map<String, Object> get(long userId) {
        Map<String, Object> row = repo.find(userId);
        if (row == null) {
            Map<String, Object> defaults = new LinkedHashMap<>();
            defaults.put("user_id", userId);
            defaults.put("in_app_enabled", true);
            defaults.put("push_enabled", false);
            defaults.put("email_enabled", false);
            defaults.put("push_consent_at", null);
            defaults.put("push_delivery_enabled", false);
            return defaults;
        }
        Map<String, Object> out = new LinkedHashMap<>(row);
        out.put("push_delivery_enabled", false);
        return out;
    }

    @Transactional
    public Map<String, Object> save(long userId, NotificationPreferencesRequest req) {
        return getWithDeliveryFlag(repo.save(userId,
                req.getInAppEnabled(), req.getPushEnabled(), req.getEmailEnabled()));
    }

    private Map<String, Object> getWithDeliveryFlag(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(row);
        out.put("push_delivery_enabled", false);
        return out;
    }
}
