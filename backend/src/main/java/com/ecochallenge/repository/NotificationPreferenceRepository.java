package com.ecochallenge.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** Préférences de notification et consentement push (prérequis R12). */
@Repository
public class NotificationPreferenceRepository {
    private final JdbcTemplate jdbc;
    public NotificationPreferenceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<String, Object> find(long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM user_notification_preferences WHERE user_id=?", userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> save(long userId, boolean inApp, boolean push, boolean email) {
        jdbc.update("INSERT INTO user_notification_preferences(user_id,in_app_enabled,push_enabled,email_enabled,push_consent_at) " +
                        "VALUES(?,?,?,?,CASE WHEN ? THEN NOW() ELSE NULL END) " +
                        "ON DUPLICATE KEY UPDATE in_app_enabled=VALUES(in_app_enabled), push_enabled=VALUES(push_enabled), " +
                        "email_enabled=VALUES(email_enabled), " +
                        "push_consent_at=IF(VALUES(push_enabled)=TRUE, COALESCE(push_consent_at, NOW()), NULL), updated_at=NOW()",
                userId, inApp, push, email, push);
        return find(userId);
    }
}
