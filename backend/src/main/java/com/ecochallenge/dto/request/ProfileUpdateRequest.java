package com.ecochallenge.dto.request;
import jakarta.validation.constraints.*;
public class ProfileUpdateRequest {
    @NotBlank @Size(max=120) private String fullName;
    @Size(max=500) private String bio;
    @Size(max=120) private String city;
    @Size(max=500) private String avatarUrl;
    public String getFullName(){return fullName;} public void setFullName(String fullName){this.fullName=fullName;}
    public String getBio(){return bio;} public void setBio(String bio){this.bio=bio;}
    public String getCity(){return city;} public void setCity(String city){this.city=city;}
    public String getAvatarUrl(){return avatarUrl;} public void setAvatarUrl(String avatarUrl){this.avatarUrl=avatarUrl;}
}
