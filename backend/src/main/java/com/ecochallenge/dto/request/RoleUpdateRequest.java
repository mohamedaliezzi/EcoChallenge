package com.ecochallenge.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class RoleUpdateRequest {
    @NotBlank
    @Pattern(regexp = "PARTICIPANT|MODERATOR|ADMIN")
    private String role;

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}
