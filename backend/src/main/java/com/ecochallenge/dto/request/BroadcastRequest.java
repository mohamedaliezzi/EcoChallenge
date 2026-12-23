package com.ecochallenge.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Notification ciblée : tous les comptes actifs, un rôle, une équipe ou une seule personne. */
public class BroadcastRequest {
    @NotBlank
    @Pattern(regexp = "ALL|PARTICIPANT|MODERATOR|TEAM|USER")
    private String audience;
    /** Identifiant de l'équipe ou de la personne, selon l'audience. */
    private Long targetId;
    @NotBlank @Size(max = 200)
    private String title;
    @NotBlank @Size(max = 1000)
    private String message;

    public String getAudience() { return audience; }
    public void setAudience(String audience) { this.audience = audience; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
