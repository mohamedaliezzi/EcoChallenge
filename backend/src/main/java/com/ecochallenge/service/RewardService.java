package com.ecochallenge.service;

import com.ecochallenge.dto.request.RewardRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class RewardService {
    private final RewardRepository rewardRepository;
    private final PointRepository pointRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditService audit;

    public RewardService(RewardRepository rewardRepository, PointRepository pointRepository, UserRepository userRepository,
                         NotificationRepository notificationRepository, AuditLogRepository auditLogRepository, AuditService audit) {
        this.rewardRepository = rewardRepository;
        this.pointRepository = pointRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.audit = audit;
    }

    public List<Map<String, Object>> catalog() { return rewardRepository.catalog(); }
    public List<Map<String, Object>> myRewards(Long userId) { return rewardRepository.mine(userId); }
    public List<Map<String, Object>> all() { return rewardRepository.all(); }
    public List<Map<String, Object>> redemptions() { return rewardRepository.redemptions(); }

    /** Echange transactionnel : solde verrouille, stock decremente atomiquement, transaction SPEND unique. */
    @Transactional
    public Map<String, Object> redeem(Long rewardId, Long userId) {
        Map<String, Object> reward = rewardRepository.findReward(rewardId);
        if (reward == null || !Boolean.TRUE.equals(reward.get("active"))) throw new NotFoundException("Reward not found");
        requireOpen(reward);
        int cost = ((Number) reward.get("points_cost")).intValue();
        int balance = pointRepository.balanceForUpdate(userId);
        if (balance < cost) throw new BadRequestException("Insufficient points");
        if (rewardRepository.decrementStock(rewardId) == 0) throw new BadRequestException("Reward is out of stock");
        String reference = "REDEMPTION:" + userId + ":" + System.nanoTime();
        if (!pointRepository.recordSpend(userId, rewardId, cost, reference, "Echange de reward #" + rewardId)) throw new BadRequestException("Redemption reference already used");
        Long redemptionId = rewardRepository.createRedemption(userId, rewardId, cost);
        userRepository.addPoints(userId, -cost);
        notificationRepository.create(userId, "REWARD_REDEEMED", "Récompense obtenue",
                "Vous avez échangé " + cost + " points contre " + reward.get("name"), null);
        auditLogRepository.log(userId, "REDEEM_REWARD", "REWARD", rewardId, "cost=" + cost + " redemption=" + redemptionId);
        return Map.of("redemptionId", redemptionId, "rewardId", rewardId, "pointsSpent", cost, "remainingPoints", balance - cost);
    }

    private void requireOpen(Map<String, Object> reward) {
        java.time.LocalDate today = java.time.LocalDate.now();
        java.sql.Date from = (java.sql.Date) reward.get("available_from");
        java.sql.Date until = (java.sql.Date) reward.get("available_until");
        if ((from != null && today.isBefore(from.toLocalDate())) || (until != null && today.isAfter(until.toLocalDate())))
            throw new BadRequestException("Reward is not available on this date");
    }

    private void saveTerms(Long id, RewardRequest req) {
        String conditions = req.getConditions() == null || req.getConditions().isBlank() ? null : req.getConditions().trim();
        rewardRepository.setTerms(id, req.getAvailableFrom(), req.getAvailableUntil(), conditions);
    }

    private void validateWindow(RewardRequest req) {
        if (req.getAvailableFrom() != null && req.getAvailableUntil() != null && req.getAvailableUntil().isBefore(req.getAvailableFrom()))
            throw new BadRequestException("availableUntil must be on or after availableFrom");
    }

    @Transactional
    public Map<String, Object> create(RewardRequest req) {
        validateWindow(req);
        Long id = rewardRepository.create(req.getName(), req.getDescription(), req.getPointsCost(),
                req.getStock(), req.getImageUrl(), req.getActive() == null || req.getActive());
        saveTerms(id, req);
        audit.record("CREATE_REWARD", "REWARD", id, req.getName());
        return rewardRepository.findReward(id);
    }

    @Transactional
    public Map<String, Object> update(Long id, RewardRequest req) {
        validateWindow(req);
        if (rewardRepository.findReward(id) == null) throw new NotFoundException("Reward not found");
        rewardRepository.update(id, req.getName(), req.getDescription(), req.getPointsCost(),
                req.getStock(), req.getImageUrl(), req.getActive() == null || req.getActive());
        saveTerms(id, req);
        audit.record("UPDATE_REWARD", "REWARD", id, req.getName());
        return rewardRepository.findReward(id);
    }

    @Transactional
    public void delete(Long id) {
        Map<String, Object> reward = rewardRepository.findReward(id);
        if (reward == null) throw new NotFoundException("Reward not found");
        if (rewardRepository.redemptionCount(id) > 0) throw new BadRequestException("Reward already redeemed: deactivate it instead");
        if (rewardRepository.delete(id) == 0) throw new BadRequestException("Reward could not be deleted");
        audit.record("DELETE_REWARD", "REWARD", id, String.valueOf(reward.get("name")));
    }
}
