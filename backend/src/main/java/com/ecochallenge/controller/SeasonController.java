package com.ecochallenge.controller;

import com.ecochallenge.dto.request.SeasonRequest;
import com.ecochallenge.service.SeasonService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Saisons et classement saisonnier (§9.1 : /api/v1/seasons). */
@RestController
public class SeasonController {
    private final SeasonService seasonService;

    private final com.ecochallenge.service.AuditService audit;

    public SeasonController(SeasonService seasonService, com.ecochallenge.service.AuditService audit) {
        this.seasonService = seasonService;
        this.audit = audit;
    }

    @GetMapping({"/api/v1/seasons", "/api/seasons"})
    public Object list(@RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort) {
        return seasonService.list(page, size, sort);
    }

    @GetMapping({"/api/v1/seasons/{id}", "/api/seasons/{id}"})
    public Map<String, Object> get(@PathVariable long id) { return seasonService.get(id); }

    @GetMapping({"/api/v1/seasons/{id}/ranking", "/api/seasons/{id}/ranking"})
    public Object ranking(@PathVariable long id,
                          @RequestParam(name = "page", required = false) Integer page,
                          @RequestParam(name = "size", required = false) Integer size,
                          @RequestParam(name = "sort", required = false) String sort) {
        return seasonService.ranking(id, page, size, sort);
    }

    @PostMapping({"/api/v1/admin/seasons", "/api/admin/seasons"})
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> create(@Valid @RequestBody SeasonRequest req) {
        Map<String, Object> season = seasonService.create(req);
        audit.record("CREATE_SEASON", "SEASON", ((Number) season.get("id")).longValue(), req.getName());
        return season;
    }
}
