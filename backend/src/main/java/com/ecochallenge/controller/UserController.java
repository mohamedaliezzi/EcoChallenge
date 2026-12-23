package com.ecochallenge.controller;

import com.ecochallenge.dto.request.ChangePasswordRequest;
import com.ecochallenge.dto.request.ProfileUpdateRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.dto.response.UserResponse;
import com.ecochallenge.service.UserManagementService;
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
public class UserController {
    private final UserService userService;
    private final UserManagementService userManagementService;

    public UserController(UserService userService, UserManagementService userManagementService) {
        this.userService = userService;
        this.userManagementService = userManagementService;
    }

    private static final Map<String, String> USER_COLUMNS = Map.of("id", "id", "fullName", "fullName", "email", "email", "totalPoints", "totalPoints");
    private static final Map<String, Comparator<UserResponse>> USER_SORT = Map.of(
            "id", Comparator.comparing(UserResponse::getId),
            "fullName", Comparator.comparing(UserResponse::getFullName, Comparator.nullsLast(String::compareTo)),
            "email", Comparator.comparing(UserResponse::getEmail, Comparator.nullsLast(String::compareTo)),
            "totalPoints", Comparator.comparing(UserResponse::getTotalPoints, Comparator.nullsLast(Integer::compareTo)));

    @GetMapping({"/api/users/me", "/api/v1/users/me"})
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(userService.getCurrent());
    }

    @PutMapping({"/api/users/me", "/api/v1/users/me"})
    public ResponseEntity<UserResponse> updateMe(@Valid @RequestBody ProfileUpdateRequest req) {
        return ResponseEntity.ok(userService.updateProfile(req));
    }

    @PostMapping({"/api/users/me/change-password", "/api/v1/users/me/change-password"})
    public ResponseEntity<ApiMessage> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        userManagementService.changePassword(req);
        return ResponseEntity.ok(new ApiMessage("Password changed"));
    }

    @GetMapping({"/api/users", "/api/v1/users"})
    @PreAuthorize("hasRole('ADMIN')")
    public Object list(@RequestParam(name = "page", required = false) Integer page,
                       @RequestParam(name = "size", required = false) Integer size,
                       @RequestParam(name = "sort", required = false) String sort,
                       jakarta.servlet.http.HttpServletRequest request) {
        List<UserResponse> list = userService.listAll();
        if (request.getRequestURI().startsWith("/api/v1/") || PaginationUtil.requested(page, size) || sort != null) {
            PaginationUtil.Spec spec = PaginationUtil.parse(page, size, sort, USER_COLUMNS, "id", "asc");
            return PaginationUtil.paginate(list, spec, USER_SORT);
        }
        return ResponseEntity.ok(list);
    }

    /** Recherche par nom pour les invitations d'équipe : identifiant, nom, ville et appartenance à une équipe seulement. */
    @GetMapping({"/api/users/search", "/api/v1/users/search"})
    public List<Map<String, Object>> search(@RequestParam("q") String q) {
        return userService.searchPublic(q);
    }

    @GetMapping({"/api/users/{id}", "/api/v1/users/{id}"})
    @PreAuthorize("hasRole('ADMIN') or @userService.isCurrentUser(#id)")
    public ResponseEntity<UserResponse> get(@PathVariable("id") Long id) {
        return ResponseEntity.ok(userService.getById(id));
    }
}
