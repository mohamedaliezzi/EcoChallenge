package com.ecochallenge.dto.request;

import jakarta.validation.constraints.NotNull;

/** Préférences in-app/email et consentement push (prérequis R12 ; aucune livraison push fictive). */
public class NotificationPreferencesRequest {
    @NotNull
    private Boolean inAppEnabled;
    @NotNull
    private Boolean pushEnabled;
    @NotNull
    private Boolean emailEnabled;

    public Boolean getInAppEnabled() { return inAppEnabled; }
    public void setInAppEnabled(Boolean inAppEnabled) { this.inAppEnabled = inAppEnabled; }
    public Boolean getPushEnabled() { return pushEnabled; }
    public void setPushEnabled(Boolean pushEnabled) { this.pushEnabled = pushEnabled; }
    public Boolean getEmailEnabled() { return emailEnabled; }
    public void setEmailEnabled(Boolean emailEnabled) { this.emailEnabled = emailEnabled; }
}
