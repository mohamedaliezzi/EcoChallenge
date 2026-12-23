package com.ecochallenge.controller;

import com.ecochallenge.service.PointService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class PointController {
    private final PointService pointService;
    private final UserService userService;

    public PointController(PointService pointService, UserService userService) {
        this.pointService = pointService;
        this.userService = userService;
    }

    private static final Map<String, String> HISTORY_SORT = Map.of("id", "id", "amount", "amount");

    @GetMapping({"/api/me/points", "/api/v1/me/points"})
    public Map<String, Object> balance() { return pointService.balance(userService.getCurrentEntity().getId()); }

    @GetMapping({"/api/me/points/history", "/api/v1/me/points/history"})
    public Object history(@RequestParam(name = "page", required = false) Integer page,
                          @RequestParam(name = "size", required = false) Integer size,
                          @RequestParam(name = "sort", required = false) String sort,
                          jakarta.servlet.http.HttpServletRequest request) {
        List<Map<String, Object>> items = pointService.history(userService.getCurrentEntity().getId());
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, HISTORY_SORT, "id", "desc");
            return PaginationUtil.paginateMaps(items, spec, HISTORY_SORT);
        }
        return items;
    }
}
