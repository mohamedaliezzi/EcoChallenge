package com.ecochallenge.service;

import com.ecochallenge.dto.request.NotificationRequest;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.model.Notification;
import com.ecochallenge.repository.NotificationRepository;
import com.ecochallenge.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class NotificationService {
    private final NotificationRepository repo;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository repo, UserRepository userRepository) {
        this.repo = repo;
        this.userRepository = userRepository;
    }

    public List<Notification> list(Long userId, boolean unreadOnly) {
        return unreadOnly ? repo.history(userId, true) : repo.findByUser(userId);
    }

    public int unreadCount(Long userId) { return repo.unreadCount(userId); }

    public Map<String, Object> markRead(Long notificationId, Long userId) {
        if (repo.markRead(notificationId, userId) == 0) throw new NotFoundException("Notification not found");
        return Map.of("message", "ok");
    }

    /** Envoi manuel par un administrateur. */
    public Map<String, Object> create(NotificationRequest req) {
        if (userRepository.findById(req.getUserId()).isEmpty()) throw new NotFoundException("User not found");
        repo.create(req.getUserId(), req.getType(), req.getTitle(), req.getMessage(), req.getLink());
        return Map.of("message", "Notification created");
    }
}
