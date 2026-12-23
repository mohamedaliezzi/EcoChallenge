package com.ecochallenge.service;

import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.repository.AuditLogRepository;
import com.ecochallenge.repository.PointRepository;
import com.ecochallenge.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class PointService {
    private final PointRepository pointRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public PointService(PointRepository pointRepository, UserRepository userRepository, AuditLogRepository auditLogRepository) {
        this.pointRepository = pointRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public List<Map<String, Object>> history(Long userId) { return pointRepository.findByUser(userId); }

    public Map<String, Object> balance(Long userId) {
        return Map.of("userId", userId, "totalPoints", pointRepository.balance(userId));
    }

    @Transactional
    public Map<String, Object> adjust(Long userId, int amount, String reason, Long actorId) {
        if (amount == 0) throw new BadRequestException("Amount must not be zero");
        String reference = "ADJUST:" + userId + ":" + System.nanoTime();
        boolean inserted = pointRepository.adjust(userId, amount, reference, reason);
        if (!inserted) throw new BadRequestException("Adjustment reference already used");
        userRepository.addPoints(userId, amount);
        auditLogRepository.log(actorId, "ADJUST_POINTS", "USER", userId, reason + " (" + amount + ")");
        return balance(userId);
    }
}
