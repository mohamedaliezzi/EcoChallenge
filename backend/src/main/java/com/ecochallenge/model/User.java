package com.ecochallenge.model;
import java.time.LocalDateTime;
public class User {
    private Long id; private String fullName; private String email; private String passwordHash;
    private String bio; private String avatarUrl; private String city; private int totalPoints;
    private boolean enabled; private LocalDateTime createdAt; private LocalDateTime updatedAt;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getFullName(){return fullName;} public void setFullName(String fullName){this.fullName=fullName;}
    public String getEmail(){return email;} public void setEmail(String email){this.email=email;}
    public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String passwordHash){this.passwordHash=passwordHash;}
    public String getBio(){return bio;} public void setBio(String bio){this.bio=bio;}
    public String getAvatarUrl(){return avatarUrl;} public void setAvatarUrl(String avatarUrl){this.avatarUrl=avatarUrl;}
    public String getCity(){return city;} public void setCity(String city){this.city=city;}
    public int getTotalPoints(){return totalPoints;} public void setTotalPoints(int totalPoints){this.totalPoints=totalPoints;}
    public boolean isEnabled(){return enabled;} public void setEnabled(boolean enabled){this.enabled=enabled;}
    public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime createdAt){this.createdAt=createdAt;}
    public LocalDateTime getUpdatedAt(){return updatedAt;} public void setUpdatedAt(LocalDateTime updatedAt){this.updatedAt=updatedAt;}
}
