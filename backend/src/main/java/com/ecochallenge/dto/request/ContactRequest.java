package com.ecochallenge.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Message du site public. « website » est un champ piège : invisible à l'écran, seul un robot le remplit. */
public class ContactRequest {
    @NotBlank @Size(max = 120)
    private String name;
    @NotBlank @Email @Size(max = 190)
    private String email;
    @NotBlank @Size(max = 160)
    private String subject;
    @NotBlank @Size(min = 10, max = 2000)
    private String message;
    private String website;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
}
