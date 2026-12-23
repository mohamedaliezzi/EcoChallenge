package com.ecochallenge.controller;

import com.ecochallenge.dto.request.MissionRequest;
import com.ecochallenge.service.MissionService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class MissionController {
    private final MissionService missionService;
    private final UserService userService;

    private final com.ecochallenge.service.AuditService audit;

    public MissionController(MissionService missionService, UserService userService, com.ecochallenge.service.AuditService audit) {
        this.audit = audit;
        this.missionService = missionService;
        this.userService = userService;
    }

    private static final Map<String, String> MISSION_COLUMNS = Map.of(
            "id", "id", "code", "code", "target_value", "target_value", "xp_reward", "xp_reward", "points_reward", "points_reward");

    private Object maybePaginate(List<Map<String, Object>> items, Integer page, Integer size, String sort,
                                 jakarta.servlet.http.HttpServletRequest request) {
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, MISSION_COLUMNS, "id", "asc");
            return PaginationUtil.paginateMaps(items, spec, MISSION_COLUMNS);
        }
        return items;
    }

    @GetMapping({"/api/v1/missions", "/api/missions"})
    public Object list(@RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(missionService.list(), page, size, sort, request);
    }

    @GetMapping({"/api/v1/missions/{id}", "/api/missions/{id}"})
    public Map<String, Object> get(@PathVariable long id) { return missionService.get(id); }

    @GetMapping({"/api/v1/me/missions", "/api/me/missions"})
    public Object myMissions(@RequestParam(name = "page", required = false) Integer page,
                             @RequestParam(name = "size", required = false) Integer size,
                             @RequestParam(name = "sort", required = false) String sort,
                             jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(missionService.forUser(userService.getCurrentEntity().getId()), page, size, sort, request);
    }

    @PostMapping({"/api/v1/admin/missions", "/api/admin/missions"})
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> create(@Valid @RequestBody MissionRequest req) {
        Map<String, Object> mission = missionService.create(req);
        audit.record("CREATE_MISSION", "MISSION", ((Number) mission.get("id")).longValue(), req.getTitle());
        return mission;
    }

    @PatchMapping({"/api/v1/admin/missions/{id}", "/api/admin/missions/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> setActive(@PathVariable long id, @RequestParam boolean active) {
        Map<String, Object> mission = missionService.setActive(id, active);
        audit.record(active ? "ENABLE_MISSION" : "DISABLE_MISSION", "MISSION", id, null);
        return mission;
    }
}
