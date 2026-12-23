package com.ecochallenge.service;

import com.ecochallenge.dto.request.ChangePasswordRequest;
import com.ecochallenge.dto.request.RoleUpdateRequest;
import com.ecochallenge.dto.request.UserStatusRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.AuditLogRepository;
import com.ecochallenge.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class UserManagementService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogRepository auditLogRepository;
    private final UserService userService;
    private final TokenService tokenService;

    public UserManagementService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                 AuditLogRepository auditLogRepository, UserService userService, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogRepository = auditLogRepository;
        this.userService = userService;
        this.tokenService = tokenService;
    }

    public List<Map<String, Object>> listForAdmin(String q, Boolean enabled, String role) {
        return userRepository.findAllForAdmin(q, enabled, role);
    }

    @Transactional
    public Map<String, Object> setEnabled(Long id, UserStatusRequest req, Long actorId) {
        User target = userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (target.getId().equals(actorId) && !req.getEnabled()) throw new BadRequestException("You cannot disable your own account");
        userRepository.setEnabled(id, req.getEnabled());
        if (!req.getEnabled()) tokenService.invalidateUserTokens(id, "DISABLE_USER");
        auditLogRepository.log(actorId, req.getEnabled() ? "ENABLE_USER" : "DISABLE_USER", "USER", id, target.getEmail());
        return Map.of("id", id, "enabled", req.getEnabled());
    }

    @Transactional
    public Map<String, Object> updateRole(Long id, RoleUpdateRequest req, Long actorId) {
        User target = userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        userRepository.replaceRole(id, req.getRole());
        tokenService.invalidateUserTokens(id, "UPDATE_ROLE");
        auditLogRepository.log(actorId, "UPDATE_ROLE", "USER", id, target.getEmail() + " -> " + req.getRole());
        return Map.of("id", id, "roles", userRepository.findRoleNames(id));
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        User u = userService.getCurrentEntity();
        if (!passwordEncoder.matches(req.getOldPassword(), u.getPasswordHash())) {
            throw new BadRequestException("Old password is incorrect");
        }
        if (passwordEncoder.matches(req.getNewPassword(), u.getPasswordHash())) {
            throw new BadRequestException("New password must be different");
        }
        userRepository.updatePassword(u.getId(), passwordEncoder.encode(req.getNewPassword()));
        tokenService.invalidateUserTokens(u.getId(), "CHANGE_PASSWORD");
        auditLogRepository.log(u.getId(), "CHANGE_PASSWORD", "USER", u.getId(), null);
    }
}
