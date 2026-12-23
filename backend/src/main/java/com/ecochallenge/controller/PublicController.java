package com.ecochallenge.controller;

import com.ecochallenge.dto.request.ContactRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.repository.ContactMessageRepository;
import com.ecochallenge.repository.PublicRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Points d'accès du site vitrine, consultables sans compte. */
@RestController
@RequestMapping("/api/v1/public")
public class PublicController {
    private final PublicRepository repo;
    private final ContactMessageRepository contactMessages;

    public PublicController(PublicRepository repo, ContactMessageRepository contactMessages) {
        this.repo = repo;
        this.contactMessages = contactMessages;
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() { return repo.stats(); }

    @GetMapping("/teams")
    public List<Map<String, Object>> teams() { return repo.teams(); }

    @GetMapping("/progression")
    public Map<String, Object> progression() { return Map.of("levels", repo.levels(), "badges", repo.badges()); }

    @PostMapping("/contact")
    public ResponseEntity<ApiMessage> contact(@Valid @RequestBody ContactRequest req) {
        // Un robot reçoit la même réponse qu'un visiteur, mais rien n'est enregistré.
        if (req.getWebsite() == null || req.getWebsite().isBlank()) {
            contactMessages.create(req.getName().trim(), req.getEmail().trim(), req.getSubject().trim(), req.getMessage().trim());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(new ApiMessage("Message received"));
    }
}
