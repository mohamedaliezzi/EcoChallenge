package com.ecochallenge;

import com.ecochallenge.dto.request.ChangePasswordRequest;
import com.ecochallenge.dto.request.ChallengeImpactRequest;
import com.ecochallenge.dto.request.ImpactFactorRequest;
import com.ecochallenge.dto.request.RoleUpdateRequest;
import com.ecochallenge.dto.request.UserStatusRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.GamificationRepository;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** LOT 3 : points, récompenses, profil/mot de passe, rôles, gamification et impact. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Lot3FeaturesIntegrationTest {

    @Autowired UserRepository userRepository;
    @Autowired GamificationRepository gamificationRepository;
    @Autowired PointService pointService;
    @Autowired RewardService rewardService;
    @Autowired UserManagementService userManagementService;
    @Autowired GamificationService gamificationService;
    @Autowired ParticipationService participationService;
    @Autowired ChallengeService challengeService;

    private void authenticate(String email, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                email, "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    private static byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
    }

    @Test
    void pointHistoryAndAdminAdjustmentAreAudited() {
        User ali = userRepository.findByEmail("ali@ecochallenge.local").orElseThrow();
        User admin = userRepository.findByEmail("admin@ecochallenge.local").orElseThrow();
        assertEquals(130, pointService.balance(ali.getId()).get("totalPoints"));
        assertFalse(pointService.history(ali.getId()).isEmpty());

        Map<String, Object> result = pointService.adjust(ali.getId(), 25, "Bonus test", admin.getId());
        assertEquals(155, result.get("totalPoints"));
        assertEquals(1, pointService.history(ali.getId()).stream()
                .filter(t -> "ADJUST".equals(String.valueOf(t.get("type")))).count());
        assertThrows(BadRequestException.class, () -> pointService.adjust(ali.getId(), 0, "invalide", admin.getId()));
    }

    @Test
    void rewardRedeemIsTransactionalAndChecksStockAndBalance() {
        User ali = userRepository.findByEmail("ali@ecochallenge.local").orElseThrow();
        User sara = userRepository.findByEmail("sara@ecochallenge.local").orElseThrow();

        assertThrows(BadRequestException.class, () -> rewardService.redeem(1L, sara.getId())); // 50 < 100

        int stockBefore = ((Number) rewardService.all().stream().filter(r -> r.get("id").equals(1L)).findFirst()
                .orElseThrow().get("stock")).intValue();
        Map<String, Object> redeemed = rewardService.redeem(1L, ali.getId());
        assertEquals(100, redeemed.get("pointsSpent"));
        assertEquals(30, redeemed.get("remainingPoints"));
        assertEquals(1, rewardService.myRewards(ali.getId()).size());
        int stockAfter = ((Number) rewardService.all().stream().filter(r -> r.get("id").equals(1L)).findFirst()
                .orElseThrow().get("stock")).intValue();
        assertEquals(stockBefore - 1, stockAfter);
        assertEquals(30, pointService.balance(ali.getId()).get("totalPoints"));
    }

    @Test
    void changePasswordRequiresValidOldPasswordAndRejectsReuse() {
        authenticate("ali@ecochallenge.local", "PARTICIPANT");
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setOldPassword("Password123!");
        req.setNewPassword("NewPassword123!");
        assertDoesNotThrow(() -> userManagementService.changePassword(req));
        assertThrows(BadRequestException.class, () -> userManagementService.changePassword(req)); // ancien mot de passe désormais invalide
    }

    @Test
    void adminCanChangeStatusAndRoleButCannotDisableItself() {
        User admin = userRepository.findByEmail("admin@ecochallenge.local").orElseThrow();
        User youssef = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();

        UserStatusRequest disable = new UserStatusRequest();
        disable.setEnabled(false);
        assertThrows(BadRequestException.class, () -> userManagementService.setEnabled(admin.getId(), disable, admin.getId()));
        userManagementService.setEnabled(youssef.getId(), disable, admin.getId());
        assertFalse(userRepository.findById(youssef.getId()).orElseThrow().isEnabled());

        RoleUpdateRequest role = new RoleUpdateRequest();
        role.setRole("MODERATOR");
        Map<String, Object> updated = userManagementService.updateRole(youssef.getId(), role, admin.getId());
        assertTrue(((List<?>) updated.get("roles")).contains("MODERATOR"));
        assertFalse(userRepository.findRoleNames(youssef.getId()).contains("PARTICIPANT"));
    }

    @Test
    void approvalAwardsXpStreakAndEarnedBadges() throws java.io.IOException {
        User youssef = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();

        assertTrue(gamificationService.xpHistory(youssef.getId()).isEmpty());
        var challenge = challengeService.get(3L);
        MockMultipartFile proof = new MockMultipartFile("files", "p.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(challenge.getId(), youssef.getId(), "XP test", List.of(proof));
        long pid = ((Number) submitted.get("id")).longValue();
        participationService.approve(pid, moderator.getId(), "OK");

        Map<String, Object> progress = gamificationService.progression(youssef.getId());
        assertEquals(30, ((Number) progress.get("xp_total")).intValue());
        assertEquals(1, gamificationService.xpHistory(youssef.getId()).size());
        assertEquals(1, ((Number) gamificationService.streak(youssef.getId()).get("current_streak")).intValue());
        assertTrue(gamificationService.myBadges(youssef.getId()).stream()
                .anyMatch(b -> "FIRST_PARTICIPATION".equals(b.get("code"))));
    }

    @Test
    void impactIsRecordedOnlyWhenFactorIsDocumented() throws java.io.IOException {
        User youssef = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();
        var challenge = challengeService.get(3L);

        ImpactFactorRequest factor = new ImpactFactorRequest();
        factor.setValue(new BigDecimal("0.15"));
        factor.setSource("Test documenté - facteur de démonstration");
        gamificationService.setFactorValue("BIKE_KM", factor);

        ChallengeImpactRequest config = new ChallengeImpactRequest();
        config.setFactorCode("BIKE_KM");
        config.setQuantity(new BigDecimal("10"));
        gamificationService.setChallengeImpact(challenge.getId(), config);

        MockMultipartFile proof = new MockMultipartFile("files", "p.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(challenge.getId(), youssef.getId(), "Impact test", List.of(proof));
        long pid = ((Number) submitted.get("id")).longValue();
        participationService.approve(pid, moderator.getId(), "OK");

        Map<String, Object> impact = gamificationService.impactSummary(youssef.getId());
        assertEquals(1, impact.get("calculated"));
        assertEquals(1, gamificationRepository.impactHistory(youssef.getId()).size());
    }
}
