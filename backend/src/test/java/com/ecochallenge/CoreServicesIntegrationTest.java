package com.ecochallenge;

import com.ecochallenge.dto.request.LoginRequest;
import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.*;
import com.ecochallenge.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CoreServicesIntegrationTest {

    @Autowired AuthService authService;
    @Autowired ChallengeService challengeService;
    @Autowired ParticipationService participationService;
    @Autowired UserRepository userRepository;
    @Autowired PointRepository pointRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired FileStorageService fileStorageService;

    private static byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
    }

    @Test
    void loginReturnsJwtAndRoles() {
        LoginRequest req = new LoginRequest();
        req.setEmail("moderator@ecochallenge.local");
        req.setPassword("Password123!");
        var res = authService.login(req);
        assertNotNull(res.getToken());
        assertFalse(res.getToken().isBlank());
        assertTrue(res.getUser().getRoles().contains("MODERATOR"));
    }

    @Test
    void fileStorageRejectsFakeJpegWithTrustedExtension() {
        MockMultipartFile fake = new MockMultipartFile(
                "files", "fake.jpg", "image/jpeg", "not-a-real-image".getBytes());
        assertThrows(BadRequestException.class, () -> fileStorageService.store(fake));
    }

    @Test
    void challengeFiltersWork() {
        List<?> easy = challengeService.list("ACTIVE", null, "EASY", null);
        assertFalse(easy.isEmpty());
        List<?> searched = challengeService.list(null, null, null, "velo");
        assertEquals(1, searched.size());
    }

    @Test
    void approvalIsTransactionalAndIdempotent() throws java.io.IOException {
        User participant = userRepository.findByEmail("sara@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();
        var challenge = challengeService.get(3L); // Sara has not participated in this challenge in seed data
        int before = participant.getTotalPoints();

        MockMultipartFile proof = new MockMultipartFile(
                "files", "proof.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(challenge.getId(), participant.getId(), "Preuve de test", List.of(proof));
        Long participationId = ((Number) submitted.get("id")).longValue();
        assertEquals("PENDING", submitted.get("status"));
        assertEquals(1, ((List<?>) submitted.get("media")).size());

        Map<String, Object> approved = participationService.approve(participationId, moderator.getId(), "Preuve valide");
        assertEquals("APPROVED", approved.get("status"));
        assertEquals(challenge.getPoints(), ((Number) approved.get("pointsAwarded")).intValue());

        User after = userRepository.findById(participant.getId()).orElseThrow();
        assertEquals(before + challenge.getPoints(), after.getTotalPoints());

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM point_transactions WHERE participation_id = ?", Integer.class, participationId);
        assertEquals(1, count);

        assertThrows(BadRequestException.class, () -> participationService.approve(participationId, moderator.getId(), "again"));
        Integer countAfterRepeat = jdbc.queryForObject(
                "SELECT COUNT(*) FROM point_transactions WHERE participation_id = ?", Integer.class, participationId);
        assertEquals(1, countAfterRepeat);

        assertTrue(notificationRepository.findByUser(participant.getId()).stream()
                .anyMatch(n -> "PARTICIPATION_APPROVED".equals(n.getType())
                        && n.getMessage().contains(challenge.getTitle())));
    }

    @Test
    void rejectionCreatesNotificationAndNoPoints() throws java.io.IOException {
        User participant = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();
        var challenge = challengeService.get(4L); // Youssef was rejected on challenge 4 in seed; use challenge 3 instead
        var target = challengeService.get(5L); // Douche de 5 minutes
        int before = userRepository.findById(participant.getId()).orElseThrow().getTotalPoints();

        MockMultipartFile proof = new MockMultipartFile("files", "proof.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(target.getId(), participant.getId(), "Test refus", List.of(proof));
        Long id = ((Number) submitted.get("id")).longValue();
        Map<String, Object> rejected = participationService.reject(id, moderator.getId(), "Preuve insuffisante");
        assertEquals("REJECTED", rejected.get("status"));
        assertEquals(0, ((Number) rejected.get("pointsAwarded")).intValue());
        assertEquals(before, userRepository.findById(participant.getId()).orElseThrow().getTotalPoints());
        assertTrue(notificationRepository.findByUser(participant.getId()).stream()
                .anyMatch(n -> "PARTICIPATION_REJECTED".equals(n.getType())));
        assertNotNull(challenge);
    }
}
