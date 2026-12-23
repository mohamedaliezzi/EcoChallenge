package com.ecochallenge;

import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.GamificationRepository;
import com.ecochallenge.repository.PointRepository;
import com.ecochallenge.repository.RewardRepository;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.service.ParticipationService;
import com.ecochallenge.service.RewardService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** LOT G : concurrence réelle sur MySQL isolé (ecochallenge_test) avec vérification des lignes. */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyIntegrationTest {

    @Autowired ParticipationService participationService;
    @Autowired RewardService rewardService;
    @Autowired UserRepository userRepository;
    @Autowired RewardRepository rewardRepository;
    @Autowired PointRepository pointRepository;
    @Autowired GamificationRepository gamificationRepository;
    @Autowired JdbcTemplate jdbc;

    private final List<Long> isolatedUserIds = new ArrayList<>();
    private final List<Long> isolatedRewardIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (Long uid : isolatedUserIds) cleanupUser(uid);
        for (Long rid : isolatedRewardIds) jdbc.update("DELETE FROM rewards WHERE id=?", rid);
        isolatedUserIds.clear();
        isolatedRewardIds.clear();
    }

    private long isolatedUser() {
        String tag = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User u = new User();
        u.setFullName("Concurrence " + tag);
        u.setEmail("conc-" + tag + "@ecochallenge.test");
        u.setPasswordHash("$2a$10$rFJAfhBGVcMXamkAy5pzvuDYiXN8tm2NW.3uwGVEr1z56njVRjsHi");
        u.setEnabled(true);
        long id = userRepository.create(u);
        userRepository.addRole(id, "PARTICIPANT");
        isolatedUserIds.add(id);
        return id;
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    /** Déclenche réellement N transactions concurrentes sur MySQL via des threads indépendants. */
    private List<Object> race(List<Callable<Object>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> task : tasks) {
            futures.add(pool.submit(() -> {
                start.await();
                return task.call();
            }));
        }
        start.countDown();
        List<Object> results = new ArrayList<>();
        try {
            for (Future<Object> f : futures) {
                try {
                    results.add(f.get(30, TimeUnit.SECONDS));
                } catch (ExecutionException e) {
                    results.add(e.getCause());
                }
            }
        } finally {
            pool.shutdownNow();
        }
        return results;
    }

    private static byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
    }

    private void cleanupUser(Long uid) {
        jdbc.update("UPDATE participations SET reviewed_by=NULL WHERE reviewed_by=?", uid);
        jdbc.update("UPDATE audit_logs SET actor_id=NULL WHERE actor_id=?", uid);
        jdbc.update("DELETE FROM notifications WHERE user_id=?", uid);
        jdbc.update("DELETE FROM point_transactions WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_xp_transactions WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_badges WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_levels WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_streaks WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_impact WHERE user_id=?", uid);
        jdbc.update("DELETE FROM mission_progress WHERE user_id=?", uid);
        jdbc.update("DELETE FROM reward_redemptions WHERE user_id=?", uid);
        jdbc.update("DELETE FROM team_members WHERE user_id=?", uid);
        jdbc.update("DELETE FROM favorites WHERE user_id=?", uid);
        jdbc.update("DELETE FROM participation_media WHERE participation_id IN (SELECT id FROM participations WHERE user_id=?)", uid);
        jdbc.update("DELETE FROM participation_reviews WHERE participation_id IN (SELECT id FROM participations WHERE user_id=?)", uid);
        jdbc.update("DELETE FROM participations WHERE user_id=?", uid);
        jdbc.update("DELETE FROM refresh_tokens WHERE user_id=?", uid);
        jdbc.update("DELETE FROM password_reset_tokens WHERE user_id=?", uid);
        jdbc.update("DELETE FROM revoked_access_tokens WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_token_versions WHERE user_id=?", uid);
        jdbc.update("DELETE FROM user_roles WHERE user_id=?", uid);
        jdbc.update("DELETE FROM users WHERE id=?", uid);
    }

    @Test
    void doubleApprovalCreditsPointsXpAndReviewExactlyOnce() throws Exception {
        long uid = isolatedUser();
        long moderatorId = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow().getId();
        MockMultipartFile proof = new MockMultipartFile("files", "concurrence.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(1L, uid, "Tri concurrent", List.of(proof));
        long pid = ((Number) submitted.get("id")).longValue();
        String txRef = "PARTICIPATION:" + pid + ":APPROVE";
        String xpRef = "XP:" + pid + ":APPROVE";

        List<Object> results = race(List.of(
                () -> participationService.approve(pid, moderatorId, "Concurrent 1"),
                () -> participationService.approve(pid, moderatorId, "Concurrent 2")));

        long successes = results.stream().filter(r -> r instanceof Map).count();
        long failures = results.stream().filter(r -> r instanceof BadRequestException).count();
        assertEquals(1, successes, "Une seule approbation doit réussir : " + results);
        assertEquals(1, failures, "La seconde approbation doit être rejetée : " + results);

        assertEquals("APPROVED", jdbc.queryForObject("SELECT status FROM participations WHERE id=?", String.class, pid));
        assertEquals(50, ((Number) jdbc.queryForObject("SELECT points_awarded FROM participations WHERE id=?", Integer.class, pid)).intValue());
        assertEquals(1, count("SELECT COUNT(*) FROM participation_reviews WHERE participation_id=? AND decision='APPROVED'", pid));
        assertEquals(1, count("SELECT COUNT(*) FROM point_transactions WHERE reference=?", txRef));
        assertEquals(1, count("SELECT COUNT(*) FROM user_xp_transactions WHERE reference=?", xpRef));
        assertEquals(50, ((Number) jdbc.queryForObject("SELECT xp_total FROM user_levels WHERE user_id=?", Integer.class, uid)).intValue());
        assertEquals(50, ((Number) jdbc.queryForObject("SELECT total_points FROM users WHERE id=?", Integer.class, uid)).intValue());
        assertEquals(1, count("SELECT COUNT(*) FROM notifications WHERE user_id=? AND type='PARTICIPATION_APPROVED'", uid));
    }

    @Test
    void doubleRedemptionWithStockOneNeverOversells() throws Exception {
        long uid = isolatedUser();
        long rewardId = rewardRepository.create("CONCURRENT_STOCK_1", "Stock limite", 100, 1, null, true);
        isolatedRewardIds.add(rewardId);
        assertTrue(pointRepository.award(uid, null, 300, "CONCURRENT_CREDIT:" + uid, "Credit de test"));
        userRepository.addPoints(uid, 300);

        List<Object> results = race(List.of(
                () -> rewardService.redeem(rewardId, uid),
                () -> rewardService.redeem(rewardId, uid)));

        long successes = results.stream().filter(r -> r instanceof Map).count();
        long failures = results.stream().filter(r -> r instanceof BadRequestException).count();
        assertEquals(1, successes, "Un seul échange doit réussir : " + results);
        assertEquals(1, failures, "Le second échange doit échouer : " + results);

        assertEquals(0, ((Number) jdbc.queryForObject("SELECT stock FROM rewards WHERE id=?", Integer.class, rewardId)).intValue());
        assertEquals(1, count("SELECT COUNT(*) FROM reward_redemptions WHERE user_id=? AND reward_id=?", uid, rewardId));
        assertEquals(1, count("SELECT COUNT(*) FROM user_rewards WHERE user_id=? AND reward_id=?", uid, rewardId));
        assertEquals(1, count("SELECT COUNT(*) FROM point_transactions WHERE user_id=? AND type='SPEND' AND reference LIKE 'REDEMPTION:%'", uid));
        assertEquals(200, ((Number) jdbc.queryForObject("SELECT total_points FROM users WHERE id=?", Integer.class, uid)).intValue());
    }

    @Test
    void doubleXpAwardWithSameReferenceIsIdempotent() throws Exception {
        long uid = isolatedUser();
        gamificationRepository.initializeUser(uid);
        String ref = "CONCURRENT_XP:" + uid;

        List<Object> results = race(List.of(
                () -> gamificationRepository.awardXp(uid, null, 30, ref, "XP concurrent 1"),
                () -> gamificationRepository.awardXp(uid, null, 30, ref, "XP concurrent 2")));

        assertEquals(1, results.stream().filter(Boolean.TRUE::equals).count(), "Une seule attribution XP : " + results);
        assertEquals(1, results.stream().filter(Boolean.FALSE::equals).count(), "La seconde est idempotente : " + results);
        assertEquals(1, count("SELECT COUNT(*) FROM user_xp_transactions WHERE user_id=? AND reference=?", uid, ref));
        assertEquals(30, ((Number) jdbc.queryForObject("SELECT xp_total FROM user_levels WHERE user_id=?", Integer.class, uid)).intValue());
    }
}
