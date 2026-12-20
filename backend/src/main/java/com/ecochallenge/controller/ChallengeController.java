package com.ecochallenge.controller;
import com.ecochallenge.dto.request.ChallengeRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.model.Challenge;
import com.ecochallenge.service.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class ChallengeController {
    private final ChallengeService challengeService;
    private final UserService userService;
    public ChallengeController(ChallengeService challengeService, UserService userService){ this.challengeService=challengeService; this.userService=userService; }

    @GetMapping("/api/challenges")
    public List<Challenge> list(@RequestParam(name="status", required=false) String status,
                                @RequestParam(name="categoryId", required=false) Long categoryId,
                                @RequestParam(name="difficulty", required=false) String difficulty,
                                @RequestParam(name="q", required=false) String q){
        return challengeService.list(status, categoryId, difficulty, q);
    }

    @GetMapping("/api/challenges/{id}")
    public Challenge get(@PathVariable("id") Long id){ return challengeService.get(id); }

    @PostMapping("/api/admin/challenges")
    public ResponseEntity<Challenge> create(@Valid @RequestBody ChallengeRequest req){
        Long userId = userService.getCurrentEntity().getId();
        return ResponseEntity.ok(challengeService.create(req, userId));
    }

    @PutMapping("/api/admin/challenges/{id}")
    public ResponseEntity<Challenge> update(@PathVariable("id") Long id, @Valid @RequestBody ChallengeRequest req){
        return ResponseEntity.ok(challengeService.update(id, req));
    }

    @DeleteMapping("/api/admin/challenges/{id}")
    public ResponseEntity<ApiMessage> delete(@PathVariable("id") Long id){
        challengeService.delete(id); return ResponseEntity.ok(new ApiMessage("Deleted"));
    }
}
