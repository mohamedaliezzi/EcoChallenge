package com.ecochallenge.controller;

import com.ecochallenge.service.ChallengeMediaService;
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
import java.util.Map;

/** Galerie et ressources des défis (§8.1 P2). */
@RestController
public class ChallengeMediaController {
    private final ChallengeMediaService service;
    private final UserService userService;

    public ChallengeMediaController(ChallengeMediaService service, UserService userService) {
        this.service = service;
        this.userService = userService;
    }

    @GetMapping({"/api/v1/challenges/{id}/media", "/api/challenges/{id}/media"})
    public Object list(@PathVariable("id") long challengeId,
                       @RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort) {
        return service.list(challengeId, page, size, sort);
    }

    @GetMapping({"/api/v1/challenges/{id}/media/{mediaId}", "/api/challenges/{id}/media/{mediaId}"})
    public ResponseEntity<Resource> download(@PathVariable("id") long challengeId, @PathVariable long mediaId) throws IOException {
        ParticipationService.MediaDownload media = service.download(challengeId, mediaId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + media.fileName().replace("\"", "") + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(media.resource());
    }

    @PostMapping(value = {"/api/v1/admin/challenges/{id}/media", "/api/admin/challenges/{id}/media"},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> add(@PathVariable("id") long challengeId,
                                   @RequestPart("file") MultipartFile file,
                                   @RequestParam(name = "caption", required = false) String caption) throws IOException {
        return service.add(challengeId, file, caption, userService.getCurrentEntity().getId());
    }
}
