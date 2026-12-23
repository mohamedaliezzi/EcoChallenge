package com.ecochallenge.dto.request;
import jakarta.validation.constraints.*;
public class RegisterRequest {
    @NotBlank @Size(max=120) private String fullName;
    @NotBlank @Email @Size(max=190) private String email;
    @NotBlank @Size(min=8, max=100) private String password;
    @Size(max=120) private String city;
    public String getFullName(){return fullName;} public void setFullName(String fullName){this.fullName=fullName;}
    public String getEmail(){return email;} public void setEmail(String email){this.email=email;}
    public String getPassword(){return password;} public void setPassword(String password){this.password=password;}
    public String getCity(){return city;} public void setCity(String city){this.city=city;}
}
