package com.ecochallenge.dto.response;
import java.util.List;
public class AuthResponse {
    private String token; private String tokenType = "Bearer"; private UserResponse user;
    private String refreshToken; private long expiresIn;
    public AuthResponse() {}
    public AuthResponse(String token, UserResponse user){ this.token=token; this.user=user; }
    public AuthResponse(String token, String refreshToken, long expiresIn, UserResponse user){
        this.token=token; this.refreshToken=refreshToken; this.expiresIn=expiresIn; this.user=user;
    }
    public String getToken(){return token;} public void setToken(String token){this.token=token;}
    public String getTokenType(){return tokenType;} public void setTokenType(String tokenType){this.tokenType=tokenType;}
    public UserResponse getUser(){return user;} public void setUser(UserResponse user){this.user=user;}
    public String getRefreshToken(){return refreshToken;} public void setRefreshToken(String refreshToken){this.refreshToken=refreshToken;}
    public long getExpiresIn(){return expiresIn;} public void setExpiresIn(long expiresIn){this.expiresIn=expiresIn;}
}
