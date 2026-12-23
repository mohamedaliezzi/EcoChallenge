package com.ecochallenge.controller;

import com.ecochallenge.service.AdminService;
import com.ecochallenge.util.PaginationUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) { this.adminService = adminService; }

    private static final Map<String, String> AUDIT_SORT = Map.of("id", "id", "action", "action", "created_at", "created_at");

    @GetMapping({"/api/admin/dashboard", "/api/v1/admin/dashboard"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public Map<String, Object> dashboard() { return adminService.dashboard(); }

    @GetMapping({"/api/admin/analytics", "/api/v1/admin/analytics"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public Map<String, Object> analytics(@RequestParam(name = "period", required = false, defaultValue = "all") String period) {
        return adminService.analytics(period);
    }

    @GetMapping({"/api/admin/audit-logs", "/api/v1/admin/audit-logs", "/api/v1/admin/audit"})
    @PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
    public Object audit(@RequestParam(name = "limit", required = false, defaultValue = "200") int limit,
                        @RequestParam(name = "page", required = false) Integer page,
                        @RequestParam(name = "size", required = false) Integer size,
                        @RequestParam(name = "sort", required = false) String sort,
                        @RequestParam(name = "q", required = false) String q,
                        @RequestParam(name = "entity", required = false) String entity,
                        jakarta.servlet.http.HttpServletRequest request) {
        List<Map<String, Object>> items = adminService.audit(Math.max(1, Math.min(1000, limit)), q, entity);
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, AUDIT_SORT, "id", "desc");
            return PaginationUtil.paginateMaps(items, spec, AUDIT_SORT);
        }
        return items;
    }
}
