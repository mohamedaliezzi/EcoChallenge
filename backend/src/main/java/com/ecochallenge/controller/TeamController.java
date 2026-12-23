package com.ecochallenge.controller;

import com.ecochallenge.dto.request.TeamRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.service.TeamService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class TeamController {
    private final TeamService teamService;
    private final UserService userService;

    public TeamController(TeamService teamService, UserService userService) {
        this.teamService = teamService;
        this.userService = userService;
    }

    private static final Map<String, String> TEAM_SORT = Map.of(
            "id", "id", "name", "name", "points", "points", "members_count", "members_count");

    @GetMapping({"/api/teams", "/api/v1/teams"})
    public Object list(@RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        List<Map<String, Object>> items = teamService.list();
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, TEAM_SORT, "points", "desc");
            return PaginationUtil.paginateMaps(items, spec, TEAM_SORT);
        }
        return items;
    }

    @GetMapping({"/api/teams/{id}", "/api/v1/teams/{id}"})
    public Map<String, Object> get(@PathVariable Long id) { return teamService.get(id); }

    @GetMapping({"/api/me/team", "/api/v1/me/team"})
    public Map<String, Object> mine() { return teamService.mine(userService.getCurrentEntity().getId()); }

    @PostMapping({"/api/teams", "/api/v1/teams"})
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody TeamRequest req) {
        return ResponseEntity.ok(teamService.create(req, userService.getCurrentEntity().getId()));
    }

    @PostMapping({"/api/teams/{id}/join", "/api/v1/teams/{id}/join"})
    public ResponseEntity<ApiMessage> join(@PathVariable Long id) {
        return ResponseEntity.ok(teamService.join(id, userService.getCurrentEntity().getId()));
    }

    @PostMapping({"/api/teams/{id}/leave", "/api/v1/teams/{id}/leave"})
    public ResponseEntity<ApiMessage> leave(@PathVariable Long id) {
        return ResponseEntity.ok(teamService.leave(id, userService.getCurrentEntity().getId()));
    }
}
