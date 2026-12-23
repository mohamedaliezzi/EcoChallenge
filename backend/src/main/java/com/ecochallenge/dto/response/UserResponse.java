package com.ecochallenge.dto.response;
import java.util.List;
public class UserResponse {
    private Long id; private String fullName; private String email; private String bio; private String avatarUrl;
    private String city; private int totalPoints; private List<String> roles;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getFullName(){return fullName;} public void setFullName(String fullName){this.fullName=fullName;}
    public String getEmail(){return email;} public void setEmail(String email){this.email=email;}
    public String getBio(){return bio;} public void setBio(String bio){this.bio=bio;}
    public String getAvatarUrl(){return avatarUrl;} public void setAvatarUrl(String avatarUrl){this.avatarUrl=avatarUrl;}
    public String getCity(){return city;} public void setCity(String city){this.city=city;}
    public int getTotalPoints(){return totalPoints;} public void setTotalPoints(int totalPoints){this.totalPoints=totalPoints;}
    public List<String> getRoles(){return roles;} public void setRoles(List<String> roles){this.roles=roles;}
}
