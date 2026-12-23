package com.ecochallenge.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class NotificationRequest {
    @NotNull
    private Long userId;
    @NotBlank
    @Size(max = 50)
    private String type;
    @NotBlank
    @Size(max = 200)
    private String title;
    @NotBlank
    @Size(max = 1000)
    private String message;
    @Size(max = 500)
    private String link;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
}
