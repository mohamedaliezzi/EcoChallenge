package com.ecochallenge.controller;

import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.service.FavoriteService;
import com.ecochallenge.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class FavoriteController {
    private final FavoriteService favoriteService;
    private final UserService userService;

    public FavoriteController(FavoriteService favoriteService, UserService userService) {
        this.favoriteService = favoriteService;
        this.userService = userService;
    }

    @GetMapping({"/api/favorites", "/api/v1/favorites"})
    public List<Map<String, Object>> list() {
        return favoriteService.list(userService.getCurrentEntity().getId());
    }

    @PostMapping({"/api/favorites/{challengeId}", "/api/v1/favorites/{challengeId}"})
    public ResponseEntity<ApiMessage> add(@PathVariable Long challengeId) {
        return ResponseEntity.ok(favoriteService.add(userService.getCurrentEntity().getId(), challengeId));
    }

    @DeleteMapping({"/api/favorites/{challengeId}", "/api/v1/favorites/{challengeId}"})
    public ResponseEntity<ApiMessage> remove(@PathVariable Long challengeId) {
        return ResponseEntity.ok(favoriteService.remove(userService.getCurrentEntity().getId(), challengeId));
    }
}
