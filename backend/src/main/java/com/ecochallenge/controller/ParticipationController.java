package com.ecochallenge.controller;
import com.ecochallenge.dto.request.ReviewRequest;
import com.ecochallenge.service.*;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.*;

@RestController
public class ParticipationController {
    private final ParticipationService participationService;
    private final UserService userService;
    public ParticipationController(ParticipationService participationService, UserService userService){
        this.participationService=participationService; this.userService=userService; }

    @PostMapping(value = "/api/challenges/{id}/participations", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String,Object>> submit(@PathVariable("id") Long challengeId,
                                                     @RequestParam(name="description", required=false) String description,
                                                     @RequestPart(name="files", required=false) List<MultipartFile> files) throws IOException {
        Long userId = userService.getCurrentEntity().getId();
        return ResponseEntity.ok(participationService.submit(challengeId, userId, description, files));
    }

    @GetMapping("/api/participations/me")
    public ResponseEntity<List<Map<String,Object>>> mine(){
        Long userId = userService.getCurrentEntity().getId();
        return ResponseEntity.ok(participationService.myParticipations(userId));
    }

    @GetMapping("/api/participations/{id}")
    public ResponseEntity<Map<String,Object>> get(@PathVariable("id") Long id){
        Long userId = userService.getCurrentEntity().getId();
        // allow admin/moderator too
        var user = userService.getCurrentEntity();
        boolean admin = userService.toResponse(user).getRoles().stream().anyMatch(r -> r.equals("ADMIN") || r.equals("MODERATOR"));
        return ResponseEntity.ok(participationService.getDetail(id, userId, admin));
    }

    @GetMapping("/api/admin/participations/pending")
    public ResponseEntity<List<Map<String,Object>>> pending(){ return ResponseEntity.ok(participationService.pending()); }

    @GetMapping("/api/admin/participations")
    public ResponseEntity<List<Map<String,Object>>> all(){ return ResponseEntity.ok(participationService.all()); }

    @PostMapping("/api/admin/participations/{id}/approve")
    public ResponseEntity<Map<String,Object>> approve(@PathVariable("id") Long id, @RequestBody(required=false) ReviewRequest req){
        Long modId = userService.getCurrentEntity().getId();
        String comment = req == null ? null : req.getComment();
        return ResponseEntity.ok(participationService.approve(id, modId, comment));
    }

    @PostMapping("/api/admin/participations/{id}/reject")
    public ResponseEntity<Map<String,Object>> reject(@PathVariable("id") Long id, @RequestBody(required=false) ReviewRequest req){
        Long modId = userService.getCurrentEntity().getId();
        String comment = req == null ? null : req.getComment();
        return ResponseEntity.ok(participationService.reject(id, modId, comment));
    }
}
