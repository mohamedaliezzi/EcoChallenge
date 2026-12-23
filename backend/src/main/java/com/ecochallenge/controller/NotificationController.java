package com.ecochallenge.controller;

import com.ecochallenge.dto.request.NotificationRequest;
import com.ecochallenge.model.Notification;
import com.ecochallenge.service.NotificationService;
import com.ecochallenge.service.UserService;
import com.ecochallenge.util.PaginationUtil;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
public class NotificationController {
    private final NotificationService notificationService;
    private final UserService userService;

    public NotificationController(NotificationService notificationService, UserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    private static final Map<String, String> NOTIFICATION_COLUMNS = Map.of(
            "id", "id", "createdAt", "createdAt", "type", "type", "isRead", "isRead");

    private static final Map<String, Comparator<Notification>> NOTIFICATION_SORT = Map.of(
            "id", Comparator.comparing(Notification::getId),
            "createdAt", Comparator.comparing(Notification::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())),
            "type", Comparator.comparing(Notification::getType, Comparator.nullsLast(String::compareTo)),
            "isRead", Comparator.comparing(Notification::isRead));

    @GetMapping({"/api/notifications", "/api/v1/notifications"})
    public Object list(@RequestParam(name = "unreadOnly", required = false, defaultValue = "false") boolean unreadOnly,
                       @RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        List<Notification> items = notificationService.list(userService.getCurrentEntity().getId(), unreadOnly);
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, NOTIFICATION_COLUMNS, "createdAt", "desc");
            return PaginationUtil.paginate(items, spec, NOTIFICATION_SORT);
        }
        return items;
    }

    @GetMapping({"/api/notifications/unread-count", "/api/v1/notifications/unread-count"})
    public Map<String, Object> unreadCount() {
        return Map.of("count", notificationService.unreadCount(userService.getCurrentEntity().getId()));
    }

    @PatchMapping({"/api/notifications/{id}/read", "/api/v1/notifications/{id}/read"})
    public ResponseEntity<Map<String, Object>> markRead(@PathVariable("id") Long id) {
        return ResponseEntity.ok(notificationService.markRead(id, userService.getCurrentEntity().getId()));
    }

    @PostMapping({"/api/notifications", "/api/v1/notifications"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody NotificationRequest req) {
        return ResponseEntity.ok(notificationService.create(req));
    }
}
