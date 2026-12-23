package com.ecochallenge.service;

import com.ecochallenge.dto.request.ProfileUpdateRequest;
import com.ecochallenge.dto.response.UserResponse;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service("userService")
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) { this.userRepository = userRepository; }

    public UserResponse toResponse(User u) {
        UserResponse r = new UserResponse();
        r.setId(u.getId());
        r.setFullName(u.getFullName());
        r.setEmail(u.getEmail());
        r.setBio(u.getBio());
        r.setAvatarUrl(u.getAvatarUrl());
        r.setCity(u.getCity());
        r.setTotalPoints(u.getTotalPoints());
        r.setRoles(userRepository.findRoleNames(u.getId()));
        return r;
    }

    public UserResponse getById(Long id) {
        return toResponse(userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found")));
    }

    public List<UserResponse> listAll() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    public List<Map<String, Object>> searchPublic(String q) {
        String query = q == null ? "" : q.trim();
        if (query.length() < 2) throw new BadRequestException("Search requires at least 2 characters");
        return userRepository.searchPublic(query, getCurrentEntity().getId(), 10);
    }

    public User getCurrentEntity() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) throw new NotFoundException("User not found");
        return userRepository.findByEmail(auth.getName()).orElseThrow(() -> new NotFoundException("User not found"));
    }

    public UserResponse getCurrent() { return toResponse(getCurrentEntity()); }

    public UserResponse updateProfile(ProfileUpdateRequest req) {
        User u = getCurrentEntity();
        userRepository.updateProfile(u.getId(), req.getFullName().trim(), req.getBio(), req.getCity(), req.getAvatarUrl());
        return getById(u.getId());
    }

    public boolean isCurrentUser(Long id) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || id == null) return false;
        return userRepository.findByEmail(auth.getName()).map(u -> id.equals(u.getId())).orElse(false);
    }

    public boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        String expected = "ROLE_" + role;
        return auth.getAuthorities().stream().anyMatch(a -> expected.equals(a.getAuthority()));
    }
}
