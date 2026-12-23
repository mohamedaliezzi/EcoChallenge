package com.ecochallenge.controller;

import com.ecochallenge.dto.request.NotificationPreferencesRequest;
import com.ecochallenge.service.NotificationPreferenceService;
import com.ecochallenge.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Préférences de notification et consentement push (R12 prérequis, sans livraison fictive). */
@RestController
public class NotificationPreferenceController {
    private final NotificationPreferenceService service;
    private final UserService userService;

    public NotificationPreferenceController(NotificationPreferenceService service, UserService userService) {
        this.service = service;
        this.userService = userService;
    }

    @GetMapping({"/api/v1/notifications/preferences", "/api/notifications/preferences"})
    public Map<String, Object> get() {
        return service.get(userService.getCurrentEntity().getId());
    }

    @PutMapping({"/api/v1/notifications/preferences", "/api/notifications/preferences"})
    public Map<String, Object> save(@Valid @RequestBody NotificationPreferencesRequest req) {
        return service.save(userService.getCurrentEntity().getId(), req);
    }
}
