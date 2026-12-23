package com.ecochallenge.controller;

import com.ecochallenge.dto.request.RewardRequest;
import com.ecochallenge.service.RewardService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class RewardController {
    private final RewardService rewardService;
    private final UserService userService;

    public RewardController(RewardService rewardService, UserService userService) {
        this.rewardService = rewardService;
        this.userService = userService;
    }

    private static final Map<String, String> REWARD_SORT = Map.of(
            "id", "id", "name", "name", "points_cost", "points_cost", "stock", "stock");

    private Object maybePaginate(List<Map<String, Object>> items, Integer page, Integer size, String sort,
                                 jakarta.servlet.http.HttpServletRequest request) {
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, REWARD_SORT, "id", "asc");
            return PaginationUtil.paginateMaps(items, spec, REWARD_SORT);
        }
        return items;
    }

    @GetMapping({"/api/rewards", "/api/v1/rewards"})
    public Object list(@RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(rewardService.catalog(), page, size, sort, request);
    }

    @GetMapping({"/api/rewards/me", "/api/v1/rewards/me"})
    public Object mine(@RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(rewardService.myRewards(userService.getCurrentEntity().getId()), page, size, sort, request);
    }

    @PostMapping({"/api/rewards/{id}/redeem", "/api/v1/rewards/{id}/redeem"})
    public ResponseEntity<Map<String, Object>> redeem(@PathVariable Long id) {
        return ResponseEntity.ok(rewardService.redeem(id, userService.getCurrentEntity().getId()));
    }

    @GetMapping({"/api/rewards/admin/all", "/api/v1/rewards/admin/all"})
    @PreAuthorize("hasRole('ADMIN')")
    public Object all(@RequestParam(name = "page", required = false) Integer page,
                      @RequestParam(name = "size", required = false) Integer size,
                      @RequestParam(name = "sort", required = false) String sort,
                      jakarta.servlet.http.HttpServletRequest request) {
        return maybePaginate(rewardService.all(), page, size, sort, request);
    }

    @GetMapping({"/api/rewards/admin/redemptions", "/api/v1/rewards/admin/redemptions"})
    @PreAuthorize("hasRole('ADMIN')")
    public Object redemptions(@RequestParam(name = "page", required = false) Integer page,
                              @RequestParam(name = "size", required = false) Integer size) {
        Map<String, String> sort = Map.of("created_at", "created_at");
        return PaginationUtil.paginateMaps(rewardService.redemptions(),
                PaginationUtil.parse(page, size, null, sort, "created_at", "desc"), sort);
    }

    @PostMapping({"/api/rewards/admin", "/api/v1/rewards/admin"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody RewardRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rewardService.create(req));
    }

    @PutMapping({"/api/rewards/admin/{id}", "/api/v1/rewards/admin/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @Valid @RequestBody RewardRequest req) {
        return ResponseEntity.ok(rewardService.update(id, req));
    }

    @DeleteMapping({"/api/rewards/admin/{id}", "/api/v1/rewards/admin/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        rewardService.delete(id);
        return ResponseEntity.ok(Map.of("message", "Reward deleted"));
    }
}
