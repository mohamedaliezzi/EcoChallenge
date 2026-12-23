package com.ecochallenge.controller;

import com.ecochallenge.dto.request.ReviewRequest;
import com.ecochallenge.service.ParticipationService;
import com.ecochallenge.service.UserService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
public class ParticipationController {
    private final ParticipationService participationService;
    private final UserService userService;

    public ParticipationController(ParticipationService participationService, UserService userService) {
        this.participationService = participationService;
        this.userService = userService;
    }

    @PostMapping(value = {"/api/challenges/{id}/participations", "/api/v1/challenges/{id}/participations",
            "/api/v1/participations", "/api/v1/participations/submit"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submit(@PathVariable(name = "id", required = false) Long pathChallengeId,
                                                      @RequestParam(name = "challengeId", required = false) Long formChallengeId,
                                                      @RequestParam(name = "description", required = false) String description,
                                                      @RequestPart(name = "files", required = false) List<MultipartFile> files) throws IOException {
        Long challengeId = pathChallengeId != null ? pathChallengeId : formChallengeId;
        if (challengeId == null) throw new com.ecochallenge.exception.BadRequestException("challengeId is required");
        Long userId = userService.getCurrentEntity().getId();
        return ResponseEntity.ok(participationService.submit(challengeId, userId, description, files));
    }

    @GetMapping({"/api/participations/me", "/api/v1/participations/me"})
    public ResponseEntity<List<Map<String, Object>>> mine() {
        Long userId = userService.getCurrentEntity().getId();
        return ResponseEntity.ok(participationService.myParticipations(userId));
    }

    @GetMapping({"/api/participations/{id}", "/api/v1/participations/{id}"})
    public ResponseEntity<Map<String, Object>> get(@PathVariable("id") Long id) {
        Long userId = userService.getCurrentEntity().getId();
        boolean canModerate = userService.hasRole("ADMIN") || userService.hasRole("MODERATOR");
        return ResponseEntity.ok(participationService.getDetail(id, userId, canModerate));
    }

    @GetMapping({"/api/participations/{participationId}/media/{mediaId}", "/api/v1/participations/{participationId}/media/{mediaId}"})
    public ResponseEntity<Resource> getMedia(@PathVariable Long participationId, @PathVariable Long mediaId) throws IOException {
        Long userId = userService.getCurrentEntity().getId();
        boolean canModerate = userService.hasRole("ADMIN") || userService.hasRole("MODERATOR");
        ParticipationService.MediaDownload download = participationService.getMediaForDownload(participationId, mediaId, userId, canModerate);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + download.fileName().replace("\"", "") + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(download.resource());
    }

    @GetMapping({"/api/admin/participations/pending", "/api/v1/admin/participations/pending", "/api/v1/admin/moderation/pending"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public ResponseEntity<List<Map<String, Object>>> pending() {
        return ResponseEntity.ok(participationService.pending());
    }

    @GetMapping({"/api/admin/participations", "/api/v1/admin/participations", "/api/v1/admin/moderation"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public ResponseEntity<List<Map<String, Object>>> all() {
        return ResponseEntity.ok(participationService.all());
    }

    /** File de modération filtrable et paginée, utilisée par le Web Admin et l'historique d'un participant. */
    @GetMapping("/api/v1/admin/moderation/search")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public Map<String, Object> search(@RequestParam(name = "status", required = false) String status,
                                      @RequestParam(name = "q", required = false) String q,
                                      @RequestParam(name = "userId", required = false) Long userId,
                                      @RequestParam(name = "page", required = false, defaultValue = "0") int page,
                                      @RequestParam(name = "size", required = false, defaultValue = "20") int size) {
        return participationService.search(status, q, userId, page, size);
    }

    @PostMapping({"/api/admin/participations/{id}/approve", "/api/v1/admin/participations/{id}/approve",
            "/api/v1/admin/moderation/{id}/approve"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public ResponseEntity<Map<String, Object>> approve(@PathVariable("id") Long id, @RequestBody(required = false) ReviewRequest req) {
        Long modId = userService.getCurrentEntity().getId();
        String comment = req == null ? null : req.getComment();
        return ResponseEntity.ok(participationService.approve(id, modId, comment));
    }

    @PostMapping({"/api/admin/participations/{id}/reject", "/api/v1/admin/participations/{id}/reject",
            "/api/v1/admin/moderation/{id}/reject"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public ResponseEntity<Map<String, Object>> reject(@PathVariable("id") Long id, @RequestBody(required = false) ReviewRequest req) {
        Long modId = userService.getCurrentEntity().getId();
        String comment = req == null ? null : req.getComment();
        return ResponseEntity.ok(participationService.reject(id, modId, comment));
    }
}
