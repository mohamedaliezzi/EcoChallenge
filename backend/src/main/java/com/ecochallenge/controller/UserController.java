package com.ecochallenge.controller;
import com.ecochallenge.dto.request.ProfileUpdateRequest;
import com.ecochallenge.dto.response.UserResponse;
import com.ecochallenge.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;
    public UserController(UserService userService){ this.userService=userService; }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(){ return ResponseEntity.ok(userService.getCurrent()); }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateMe(@Valid @RequestBody ProfileUpdateRequest req){ return ResponseEntity.ok(userService.updateProfile(req)); }

    @GetMapping
    public ResponseEntity<List<UserResponse>> list(){ return ResponseEntity.ok(userService.listAll()); }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> get(@PathVariable("id") Long id){ return ResponseEntity.ok(userService.getById(id)); }
}
