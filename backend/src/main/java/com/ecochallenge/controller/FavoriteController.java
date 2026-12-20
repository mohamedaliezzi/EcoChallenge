package com.ecochallenge.controller;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.exception.*;
import com.ecochallenge.service.UserService;
import com.ecochallenge.repository.ChallengeRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
public class FavoriteController {
    private final JdbcTemplate jdbc; private final UserService userService; private final ChallengeRepository challengeRepository;
    public FavoriteController(JdbcTemplate jdbc, UserService userService, ChallengeRepository challengeRepository){ this.jdbc=jdbc; this.userService=userService; this.challengeRepository=challengeRepository; }

    @GetMapping("/api/favorites")
    public List<Map<String,Object>> list(){
        Long userId = userService.getCurrentEntity().getId();
        return jdbc.queryForList("SELECT c.* FROM favorites f JOIN challenges c ON c.id=f.challenge_id WHERE f.user_id=? ORDER BY f.created_at DESC", userId);
    }

    @PostMapping("/api/favorites/{challengeId}")
    public ResponseEntity<ApiMessage> add(@PathVariable Long challengeId){
        challengeRepository.findById(challengeId).orElseThrow(() -> new NotFoundException("Challenge not found"));
        Long userId = userService.getCurrentEntity().getId();
        jdbc.update("INSERT IGNORE INTO favorites(user_id,challenge_id) VALUES(?,?)", userId, challengeId);
        return ResponseEntity.ok(new ApiMessage("Added to favorites"));
    }

    @DeleteMapping("/api/favorites/{challengeId}")
    public ResponseEntity<ApiMessage> remove(@PathVariable Long challengeId){
        Long userId = userService.getCurrentEntity().getId();
        jdbc.update("DELETE FROM favorites WHERE user_id=? AND challenge_id=?", userId, challengeId);
        return ResponseEntity.ok(new ApiMessage("Removed from favorites"));
    }
}
