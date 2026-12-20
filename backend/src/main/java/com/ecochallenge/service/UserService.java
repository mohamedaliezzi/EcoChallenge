package com.ecochallenge.service;
import com.ecochallenge.dto.request.ProfileUpdateRequest;
import com.ecochallenge.dto.response.UserResponse;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.UserRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserService {
    private final UserRepository userRepository;
    public UserService(UserRepository userRepository){ this.userRepository=userRepository; }

    public UserResponse toResponse(User u){
        UserResponse r = new UserResponse();
        r.setId(u.getId()); r.setFullName(u.getFullName()); r.setEmail(u.getEmail()); r.setBio(u.getBio());
        r.setAvatarUrl(u.getAvatarUrl()); r.setCity(u.getCity()); r.setTotalPoints(u.getTotalPoints());
        r.setRoles(userRepository.findRoleNames(u.getId()));
        return r;
    }
    public UserResponse getById(Long id){ return toResponse(userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"))); }
    public List<UserResponse> listAll(){ return userRepository.findAll().stream().map(this::toResponse).toList(); }
    public User getCurrentEntity(){
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow(() -> new NotFoundException("User not found"));
    }
    public UserResponse getCurrent(){ return toResponse(getCurrentEntity()); }
    public UserResponse updateProfile(ProfileUpdateRequest req){
        User u = getCurrentEntity();
        userRepository.updateProfile(u.getId(), req.getFullName().trim(), req.getBio(), req.getCity(), req.getAvatarUrl());
        return getById(u.getId());
    }
}
