package com.ecochallenge;

import com.ecochallenge.dto.request.ChallengeImpactRequest;
import com.ecochallenge.dto.request.ImpactFactorRequest;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.service.GamificationService;
import com.ecochallenge.service.ParticipationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** LOT B : un calcul d'impact publié conserve exactement son contexte même si le facteur évolue. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ImpactReproducibilityIntegrationTest {

    @Autowired GamificationService gamificationService;
    @Autowired ParticipationService participationService;
    @Autowired UserRepository userRepository;

    private static byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
    }

    private Map<String, Object> factor(String code) {
        return gamificationService.impactFactors().stream()
                .filter(f -> code.equals(f.get("code"))).findFirst().orElseThrow();
    }

    private long approveChallenge(User user, User moderator, long challengeId, String description) throws Exception {
        MockMultipartFile proof = new MockMultipartFile("files", "p.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(challengeId, user.getId(), description, List.of(proof));
        long pid = ((Number) submitted.get("id")).longValue();
        participationService.approve(pid, moderator.getId(), "OK");
        return pid;
    }

    @Test
    void impactHistoryUsesSnapshotAndNotCurrentFactorVersion() throws Exception {
        User youssef = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();

        ImpactFactorRequest v1 = new ImpactFactorRequest();
        v1.setValue(new BigDecimal("0.15"));
        v1.setSource("Document A - version initiale");
        gamificationService.setFactorValue("BIKE_KM", v1);
        int version1 = ((Number) factor("BIKE_KM").get("version")).intValue();

        ChallengeImpactRequest config = new ChallengeImpactRequest();
        config.setFactorCode("BIKE_KM");
        config.setQuantity(new BigDecimal("10"));
        gamificationService.setChallengeImpact(3L, config);
        gamificationService.setChallengeImpact(4L, config);

        long firstParticipation = approveChallenge(youssef, moderator, 3L, "Impact v1");
        Map<String, Object> first = gamificationService.impactHistory(youssef.getId()).stream()
                .filter(row -> ((Number) row.get("participation_id")).longValue() == firstParticipation)
                .findFirst().orElseThrow();
        assertEquals("BIKE_KM", first.get("factor_code"));
        assertEquals(0, new BigDecimal(String.valueOf(first.get("factor_value"))).compareTo(new BigDecimal("0.1500")));
        assertEquals(version1, ((Number) first.get("factor_version")).intValue());
        assertEquals("Document A - version initiale", first.get("factor_source"));
        assertEquals(0, new BigDecimal(String.valueOf(first.get("value"))).compareTo(new BigDecimal("1.5000")));
        assertNotNull(first.get("calculated_at"));

        // Le facteur évolue : nouvelle valeur, nouvelle source, version incrémentée.
        ImpactFactorRequest v2 = new ImpactFactorRequest();
        v2.setValue(new BigDecimal("0.30"));
        v2.setSource("Document B - mise à jour");
        gamificationService.setFactorValue("BIKE_KM", v2);
        int version2 = ((Number) factor("BIKE_KM").get("version")).intValue();
        assertTrue(version2 > version1);

        // L'ancien calcul reste rigoureusement identique.
        Map<String, Object> oldRow = gamificationService.impactHistory(youssef.getId()).stream()
                .filter(row -> ((Number) row.get("participation_id")).longValue() == firstParticipation)
                .findFirst().orElseThrow();
        assertEquals(first, oldRow);
        assertEquals(0, new BigDecimal(String.valueOf(oldRow.get("value"))).compareTo(new BigDecimal("1.5000")));
        assertEquals(version1, ((Number) oldRow.get("factor_version")).intValue());
        assertEquals("Document A - version initiale", oldRow.get("factor_source"));
        assertEquals(1, gamificationService.impactSummary(youssef.getId()).get("calculated"));

        // Un nouveau calcul utilise bien la nouvelle version.
        long secondParticipation = approveChallenge(youssef, moderator, 4L, "Impact v2");
        Map<String, Object> second = gamificationService.impactHistory(youssef.getId()).stream()
                .filter(row -> ((Number) row.get("participation_id")).longValue() == secondParticipation)
                .findFirst().orElseThrow();
        assertEquals(version2, ((Number) second.get("factor_version")).intValue());
        assertEquals("Document B - mise à jour", second.get("factor_source"));
        assertEquals(0, new BigDecimal(String.valueOf(second.get("factor_value"))).compareTo(new BigDecimal("0.3000")));
        assertEquals(0, new BigDecimal(String.valueOf(second.get("value"))).compareTo(new BigDecimal("3.0000")));
        assertEquals(2, gamificationService.impactSummary(youssef.getId()).get("calculated"));
    }
}
