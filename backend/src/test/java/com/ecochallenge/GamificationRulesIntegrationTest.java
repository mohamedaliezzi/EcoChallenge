package com.ecochallenge;

import com.ecochallenge.model.User;
import com.ecochallenge.repository.GamificationRepository;
import com.ecochallenge.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** LOT D / R08 : seuils de niveaux 2 à 5, rupture de série et attribution des badges par critères serveur. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class GamificationRulesIntegrationTest {

    @Autowired GamificationRepository repo;
    @Autowired UserRepository userRepository;

    @Test
    void levelThresholdsTwoToFiveAreComputedFromXpRules() {
        User sara = userRepository.findByEmail("sara@ecochallenge.local").orElseThrow();
        repo.initializeUser(sara.getId());
        assertEquals(1, ((Number) repo.progression(sara.getId()).get("level")).intValue());

        int[] steps = {100, 300, 600, 1000};
        int[] expectedLevels = {2, 3, 4, 5};
        String[] expectedTitles = {"Pousse", "Jeune arbre", "Bosquet", "Gardien de la foret"};
        int awarded = 0;
        for (int i = 0; i < steps.length; i++) {
            int delta = steps[i] - awarded;
            assertTrue(repo.awardXp(sara.getId(), null, delta, "TEST_LEVEL_" + steps[i], "Seuil XP"));
            awarded = steps[i];
            Map<String, Object> p = repo.progression(sara.getId());
            assertEquals(expectedLevels[i], ((Number) p.get("level")).intValue(), "XP=" + steps[i]);
            assertEquals(expectedTitles[i], p.get("title"));
        }
        assertEquals(4, repo.xpHistory(sara.getId()).size());
    }

    @Test
    void streakBreaksAfterMoreThanOneDayWithoutActivity() {
        User ali = userRepository.findByEmail("ali@ecochallenge.local").orElseThrow();
        LocalDate today = LocalDate.now();
        repo.touchStreak(ali.getId(), today.minusDays(3));
        repo.touchStreak(ali.getId(), today.minusDays(2));
        repo.touchStreak(ali.getId(), today.minusDays(1));
        assertEquals(3, ((Number) repo.streak(ali.getId()).get("current_streak")).intValue());
        repo.touchStreak(ali.getId(), today);
        assertEquals(4, ((Number) repo.streak(ali.getId()).get("current_streak")).intValue());
        assertEquals(4, ((Number) repo.streak(ali.getId()).get("longest_streak")).intValue());

        // Activité unique après une interruption de plusieurs jours : la série repart à 1,
        // mais le record (longest_streak) est conservé.
        User youssef = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();
        repo.touchStreak(youssef.getId(), today.minusDays(2));
        repo.touchStreak(youssef.getId(), today.minusDays(1));
        assertEquals(2, ((Number) repo.streak(youssef.getId()).get("current_streak")).intValue());
        repo.touchStreak(youssef.getId(), today.plusDays(3));
        assertEquals(1, ((Number) repo.streak(youssef.getId()).get("current_streak")).intValue());
        assertEquals(2, ((Number) repo.streak(youssef.getId()).get("longest_streak")).intValue());
    }

    @Test
    void badgeAwardsAreIdempotentByReferenceAndCatalogExposesCriteria() {
        User sara = userRepository.findByEmail("sara@ecochallenge.local").orElseThrow();
        long firstBadgeId = ((Number) repo.badgeDefinitions().stream()
                .filter(b -> "FIRST_PARTICIPATION".equals(b.get("code"))).findFirst().orElseThrow().get("id")).longValue();
        long pointsBadgeId = ((Number) repo.badgeDefinitions().stream()
                .filter(b -> "POINTS_500".equals(b.get("code"))).findFirst().orElseThrow().get("id")).longValue();

        assertTrue(repo.awardBadge(sara.getId(), firstBadgeId, "BADGE:" + sara.getId() + ":FIRST_PARTICIPATION"));
        assertFalse(repo.awardBadge(sara.getId(), firstBadgeId, "BADGE:" + sara.getId() + ":FIRST_PARTICIPATION"));
        assertTrue(repo.awardBadge(sara.getId(), pointsBadgeId, "BADGE:" + sara.getId() + ":POINTS_500"));
        List<Map<String, Object>> badges = repo.userBadges(sara.getId());
        assertEquals(2, badges.size());
        assertEquals(4, repo.badgesCatalog().size());
    }
}
