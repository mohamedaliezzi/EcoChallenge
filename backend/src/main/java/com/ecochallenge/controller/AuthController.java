package com.ecochallenge.controller;
import com.ecochallenge.dto.request.*;
import com.ecochallenge.dto.response.*;
import com.ecochallenge.service.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;
    public AuthController(AuthService authService, UserService userService){ this.authService=authService; this.userService=userService; }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req){ return ResponseEntity.ok(authService.register(req)); }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req){ return ResponseEntity.ok(authService.login(req)); }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(){ return ResponseEntity.ok(userService.getCurrent()); }
}
