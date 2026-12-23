package com.ecochallenge.controller;

import com.ecochallenge.dto.request.ChallengeImpactRequest;
import com.ecochallenge.dto.request.ImpactFactorRequest;
import com.ecochallenge.service.GamificationService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
public class GamificationController {
    private final GamificationService gamificationService;
    private final UserService userService;

    private final com.ecochallenge.service.AuditService audit;

    public GamificationController(GamificationService gamificationService, UserService userService,
                                  com.ecochallenge.service.AuditService audit) {
        this.audit = audit;
        this.gamificationService = gamificationService;
        this.userService = userService;
    }

    private static final Map<String, String> CODE_COLUMNS = Map.of("id", "id", "code", "code", "name", "name");
    private static final Map<String, Comparator<Map<String, Object>>> CODE_SORT = Map.of(
            "id", Comparator.comparing(m -> ((Number) m.get("id")).longValue()),
            "code", Comparator.comparing(m -> String.valueOf(m.get("code")), Comparator.nullsLast(String::compareTo)),
            "name", Comparator.comparing(m -> String.valueOf(m.get("name")), Comparator.nullsLast(String::compareTo)));

    private static final Map<String, String> XP_COLUMNS = Map.of("id", "id", "amount", "amount", "created_at", "created_at");
    private static final Map<String, Comparator<Map<String, Object>>> XP_SORT = Map.of(
            "id", Comparator.comparing(m -> ((Number) m.get("id")).longValue()),
            "amount", Comparator.comparing(m -> ((Number) m.get("amount")).intValue()),
            "created_at", Comparator.comparing(m -> String.valueOf(m.get("created_at")), Comparator.nullsLast(String::compareTo)));

    private static final Map<String, String> IMPACT_COLUMNS = Map.of("id", "id", "factor_code", "factor_code", "value", "value");
    private static final Map<String, Comparator<Map<String, Object>>> IMPACT_SORT = Map.of(
            "id", Comparator.comparing(m -> ((Number) m.get("id")).longValue()),
            "factor_code", Comparator.comparing(m -> String.valueOf(m.get("factor_code")), Comparator.nullsLast(String::compareTo)),
            "value", Comparator.comparing(m -> m.get("value") instanceof Number n ? n.doubleValue() : 0.0));

    private Object maybePaginate(List<Map<String, Object>> items, Integer page, Integer size, String sort,
                                 jakarta.servlet.http.HttpServletRequest request,
                                 Map<String, String> columns, Map<String, Comparator<Map<String, Object>>> comparators,
                                 String defaultColumn, String defaultDirection) {
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, columns, defaultColumn, defaultDirection);
            return PaginationUtil.paginate(items, spec, comparators);
        }
        return items;
    }

    @GetMapping({"/api/me/progression", "/api/v1/me/progression", "/api/v1/gamification/levels"})
    public Map<String, Object> progression() { return gamificationService.progression(userService.getCurrentEntity().getId()); }

    @GetMapping({"/api/me/xp", "/api/v1/me/xp", "/api/v1/gamification/xp"})
    public Object xpHistory(@RequestParam(name = "page", required = false) Integer page,
                            @RequestParam(name = "size", required = false) Integer size,
                            @RequestParam(name = "sort", required = false) String sort,
                            jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(gamificationService.xpHistory(userService.getCurrentEntity().getId()),
                page, size, sort, request, XP_COLUMNS, XP_SORT, "id", "desc");
    }

    @GetMapping({"/api/me/badges", "/api/v1/me/badges", "/api/v1/gamification/me/badges"})
    public Object myBadges(@RequestParam(name = "page", required = false) Integer page,
                           @RequestParam(name = "size", required = false) Integer size,
                           @RequestParam(name = "sort", required = false) String sort,
                           jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(gamificationService.myBadges(userService.getCurrentEntity().getId()),
                page, size, sort, request, CODE_COLUMNS, CODE_SORT, "id", "asc");
    }

    @GetMapping({"/api/badges", "/api/v1/badges", "/api/v1/gamification/badges"})
    public Object badgesCatalog(@RequestParam(name = "page", required = false) Integer page,
                                @RequestParam(name = "size", required = false) Integer size,
                                @RequestParam(name = "sort", required = false) String sort,
                                jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(gamificationService.badgesCatalog(),
                page, size, sort, request, CODE_COLUMNS, CODE_SORT, "id", "asc");
    }

    @GetMapping({"/api/me/streak", "/api/v1/me/streak", "/api/v1/gamification/streaks"})
    public Map<String, Object> streak() { return gamificationService.streak(userService.getCurrentEntity().getId()); }

    @GetMapping({"/api/me/stats", "/api/v1/me/stats", "/api/v1/gamification/stats"})
    public Map<String, Object> stats() { return gamificationService.personalStats(userService.getCurrentEntity().getId()); }

    @GetMapping({"/api/me/impact", "/api/v1/me/impact", "/api/v1/impact/me"})
    public Map<String, Object> impact() { return gamificationService.impactSummary(userService.getCurrentEntity().getId()); }

    @GetMapping({"/api/me/impact/history", "/api/v1/me/impact/history", "/api/v1/impact/history"})
    public Object impactHistory(@RequestParam(name = "page", required = false) Integer page,
                                @RequestParam(name = "size", required = false) Integer size,
                                @RequestParam(name = "sort", required = false) String sort,
                                jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(gamificationService.impactHistory(userService.getCurrentEntity().getId()),
                page, size, sort, request, IMPACT_COLUMNS, IMPACT_SORT, "id", "desc");
    }

    @GetMapping({"/api/challenges/{id}/impact", "/api/v1/challenges/{id}/impact", "/api/v1/impact/challenges/{id}"})
    public Map<String, Object> challengeImpact(@PathVariable Long id) { return gamificationService.challengeImpact(id); }

    @GetMapping({"/api/admin/impact/factors", "/api/v1/admin/impact/factors", "/api/v1/impact/factors"})
    @PreAuthorize("hasRole('ADMIN')")
    public Object factors(@RequestParam(name = "page", required = false) Integer page,
                          @RequestParam(name = "size", required = false) Integer size,
                          @RequestParam(name = "sort", required = false) String sort,
                          jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(gamificationService.impactFactors(),
                page, size, sort, request, CODE_COLUMNS, CODE_SORT, "id", "asc");
    }

    @PutMapping({"/api/admin/impact/factors/{code}", "/api/v1/admin/impact/factors/{code}", "/api/v1/impact/factors/{code}"})
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> setFactor(@PathVariable String code, @Valid @RequestBody ImpactFactorRequest req) {
        Map<String, Object> factor = gamificationService.setFactorValue(code, req);
        audit.record("UPDATE_IMPACT_FACTOR", "IMPACT_FACTOR", null, code + " = " + req.getValue().toPlainString() + " (" + req.getSource() + ")");
        return factor;
    }

    @PutMapping({"/api/admin/impact/challenges/{id}", "/api/v1/admin/impact/challenges/{id}", "/api/v1/impact/challenges/{id}/factors"})
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> setChallengeImpact(@PathVariable Long id, @Valid @RequestBody ChallengeImpactRequest req) {
        Map<String, Object> config = gamificationService.setChallengeImpact(id, req);
        audit.record("UPDATE_CHALLENGE_IMPACT", "CHALLENGE", id, req.getFactorCode() + " x " + req.getQuantity());
        return config;
    }
}
