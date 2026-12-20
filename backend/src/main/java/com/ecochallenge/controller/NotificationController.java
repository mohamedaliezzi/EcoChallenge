package com.ecochallenge.controller;
import com.ecochallenge.repository.NotificationRepository;
import com.ecochallenge.service.UserService;
import com.ecochallenge.exception.NotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationRepository repo;
    private final UserService userService;
    public NotificationController(NotificationRepository repo, UserService userService){ this.repo=repo; this.userService=userService; }

    @GetMapping
    public List<?> list(){ return repo.findByUser(userService.getCurrentEntity().getId()); }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Map<String,Object>> markRead(@PathVariable("id") Long id){
        int n = repo.markRead(id, userService.getCurrentEntity().getId());
        if(n==0) throw new NotFoundException("Notification not found");
        return ResponseEntity.ok(Map.of("message","ok"));
    }
}
