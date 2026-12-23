package com.ecochallenge.controller;
import com.ecochallenge.dto.request.*;
import com.ecochallenge.dto.response.*;
import com.ecochallenge.service.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class AuthController {
    private final AuthService authService;
    private final TokenService tokenService;
    private final UserService userService;

    public AuthController(AuthService authService, TokenService tokenService, UserService userService) {
        this.authService = authService;
        this.tokenService = tokenService;
        this.userService = userService;
    }

    @PostMapping({"/api/auth/register", "/api/v1/auth/register"})
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req){
        return ResponseEntity.ok(authService.register(req));
    }

    @PostMapping({"/api/auth/login", "/api/v1/auth/login"})
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req){
        return ResponseEntity.ok(authService.login(req));
    }

    @GetMapping({"/api/auth/me", "/api/v1/auth/me"})
    public ResponseEntity<UserResponse> me(){ return ResponseEntity.ok(userService.getCurrent()); }

    @PostMapping({"/api/auth/refresh", "/api/v1/auth/refresh"})
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest req){
        return ResponseEntity.ok(tokenService.refresh(req.getRefreshToken()));
    }

    @PostMapping({"/api/auth/logout", "/api/v1/auth/logout"})
    public ResponseEntity<Map<String, Object>> logout(@RequestHeader(value = "Authorization", required = false) String authorization){
        tokenService.logout(authorization);
        return ResponseEntity.ok(Map.of("message", "Logged out", "revoked", true));
    }

    @PostMapping({"/api/auth/forgot-password", "/api/v1/auth/forgot-password"})
    public ResponseEntity<Map<String, Object>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req){
        tokenService.requestPasswordReset(req);
        return ResponseEntity.ok(Map.of("message", "If the account exists, a reset link has been sent"));
    }

    @GetMapping({"/api/auth/validate-reset-token", "/api/v1/auth/validate-reset-token"})
    public ResponseEntity<Map<String, Object>> validateResetToken(@RequestParam String token){
        tokenService.validateResetToken(token);
        return ResponseEntity.ok(Map.of("valid", true));
    }

    @PostMapping({"/api/auth/reset-password", "/api/v1/auth/reset-password"})
    public ResponseEntity<Map<String, Object>> resetPassword(@Valid @RequestBody ResetPasswordRequest req){
        tokenService.resetPassword(req);
        return ResponseEntity.ok(Map.of("message", "Password updated; existing tokens revoked"));
    }
}
