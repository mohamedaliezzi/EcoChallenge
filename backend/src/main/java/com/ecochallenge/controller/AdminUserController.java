package com.ecochallenge.controller;

import com.ecochallenge.dto.request.PointAdjustRequest;
import com.ecochallenge.dto.request.RoleUpdateRequest;
import com.ecochallenge.dto.request.UserStatusRequest;
import com.ecochallenge.service.PointService;
import com.ecochallenge.service.UserManagementService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final UserManagementService userManagementService;
    private final PointService pointService;
    private final UserService userService;

    public AdminUserController(UserManagementService userManagementService, PointService pointService, UserService userService) {
        this.userManagementService = userManagementService;
        this.pointService = pointService;
        this.userService = userService;
    }

    private static final Map<String, String> ADMIN_USER_SORT = Map.of(
            "id", "id", "full_name", "full_name", "email", "email", "enabled", "enabled",
            "total_points", "total_points", "created_at", "created_at");

    @GetMapping({"/api/admin/users", "/api/v1/admin/users"})
    public Object list(@RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "enabled", required = false) Boolean enabled,
                       @RequestParam(name = "role", required = false) String role,
                       @RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        List<Map<String, Object>> items = userManagementService.listForAdmin(q, enabled, role);
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, ADMIN_USER_SORT, "id", "asc");
            return PaginationUtil.paginateMaps(items, spec, ADMIN_USER_SORT);
        }
        return items;
    }

    @GetMapping("/api/v1/admin/users/{id}/points")
    public Object points(@PathVariable Long id, @RequestParam(name = "page", required = false) Integer page,
                         @RequestParam(name = "size", required = false) Integer size) {
        Map<String, String> sort = Map.of("created_at", "created_at");
        return PaginationUtil.paginateMaps(pointService.history(id),
                PaginationUtil.parse(page, size, null, sort, "created_at", "desc"), sort);
    }

    @PatchMapping({"/api/admin/users/{id}/status", "/api/v1/admin/users/{id}/status"})
    public Map<String, Object> setStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest req) {
        return userManagementService.setEnabled(id, req, userService.getCurrentEntity().getId());
    }

    @PutMapping({"/api/admin/users/{id}/role", "/api/v1/admin/users/{id}/role"})
    public Map<String, Object> updateRole(@PathVariable Long id, @Valid @RequestBody RoleUpdateRequest req) {
        return userManagementService.updateRole(id, req, userService.getCurrentEntity().getId());
    }

    @PostMapping({"/api/admin/users/{id}/points/adjust", "/api/v1/admin/users/{id}/points/adjust"})
    public Map<String, Object> adjustPoints(@PathVariable Long id, @Valid @RequestBody PointAdjustRequest req) {
        return pointService.adjust(id, req.getAmount(), req.getReason(), userService.getCurrentEntity().getId());
    }
}
