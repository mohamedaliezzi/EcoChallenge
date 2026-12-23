package com.ecochallenge;

import com.ecochallenge.dto.request.MissionRequest;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.GamificationRepository;
import com.ecochallenge.repository.MissionRepository;
import com.ecochallenge.repository.PointRepository;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.service.MissionService;
import com.ecochallenge.service.ParticipationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** LOT D : progression des missions calculée serveur, récompenses idempotentes, dates et éligibilité. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MissionsIntegrationTest {

    @Autowired MissionService missionService;
    @Autowired MissionRepository missionRepository;
    @Autowired ParticipationService participationService;
    @Autowired GamificationRepository gamificationRepository;
    @Autowired PointRepository pointRepository;
    @Autowired UserRepository userRepository;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private static byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
    }

    private MissionRequest mission(String code, String type, int target, int xp, int points, Long badgeId,
                                   LocalDate start, LocalDate end, Long categoryId) {
        MissionRequest req = new MissionRequest();
        req.setCode(code);
        req.setTitle("Mission " + code);
        req.setDescription("Objectif de la mission " + code);
        req.setMissionType(type);
        req.setCategoryId(categoryId);
        req.setTargetValue(target);
        req.setXpReward(xp);
        req.setPointsReward(points);
        req.setBadgeId(badgeId);
        req.setStartDate(start);
        req.setEndDate(end);
        return req;
    }

    private long submitAndApprove(User user, User moderator, long challengeId, String desc) throws Exception {
        MockMultipartFile proof = new MockMultipartFile("files", "proof.jpg", "image/jpeg", jpegBytes());
        Map<String, Object> submitted = participationService.submit(challengeId, user.getId(), desc, List.of(proof));
        long pid = ((Number) submitted.get("id")).longValue();
        participationService.approve(pid, moderator.getId(), "OK");
        // Tentative de double approbation : doit échouer sans second crédit.
        assertThrows(com.ecochallenge.exception.BadRequestException.class,
                () -> participationService.approve(pid, moderator.getId(), "OK"));
        return pid;
    }

    @Test
    void missionProgressIsServerComputedAndRewardsAreIdempotent() throws Exception {
        User sara = userRepository.findByEmail("sara@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();
        long badgeId = ((Number) gamificationRepository.badgeDefinitions().stream()
                .filter(b -> "FIRST_PARTICIPATION".equals(b.get("code"))).findFirst().orElseThrow().get("id")).longValue();

        missionService.create(mission("MISSION_3_APPROVALS", "APPROVED_PARTICIPATIONS", 3,
                40, 25, badgeId, LocalDate.now().minusDays(2), LocalDate.now().plusDays(5), null));
        int pointsBefore = pointRepository.balance(sara.getId());
        int xpBefore = ((Number) gamificationRepository.progression(sara.getId()).get("xp_total")).intValue();

        // Sara a déjà 1 participation approuvée dans le seed (#3).
        assertEquals(1, missionRepository.computeProgress(sara.getId(), missionRepository.findByCode("MISSION_3_APPROVALS")));

        submitAndApprove(sara, moderator, 3L, "Mission étape 2");
        assertEquals(2, missionRepository.computeProgress(sara.getId(), missionRepository.findByCode("MISSION_3_APPROVALS")));
        assertEquals(pointsBefore + 30, pointRepository.balance(sara.getId())); // 30 pts du défi #3, pas encore de récompense

        submitAndApprove(sara, moderator, 4L, "Mission étape 3");
        Map<String, Object> progress = missionRepository.userProgressForMission(
                ((Number) missionRepository.findByCode("MISSION_3_APPROVALS").get("id")).longValue(), sara.getId());
        assertEquals(3, ((Number) progress.get("progress")).intValue());
        assertNotNull(progress.get("completed_at"));

        // Récompense unique : +30 (défi 3) + 60 (défi 4) + 25 (mission).
        assertEquals(pointsBefore + 30 + 60 + 25, pointRepository.balance(sara.getId()));
        assertEquals(xpBefore + 30 + 60 + 40,
                ((Number) gamificationRepository.progression(sara.getId()).get("xp_total")).intValue());
        assertEquals(1, gamificationRepository.userBadges(sara.getId()).stream()
                .filter(b -> "FIRST_PARTICIPATION".equals(b.get("code"))).count());

        // Recalcul manuel ne peut pas attribuer une seconde fois.
        missionService.recomputeForUser(sara.getId());
        assertEquals(pointsBefore + 30 + 60 + 25, pointRepository.balance(sara.getId()));
        assertEquals(1, missionRepository.userProgress(sara.getId()).stream()
                .filter(p -> "MISSION_3_APPROVALS".equals(p.get("code")) && p.get("completed_at") != null).count());
    }

    @Test
    void categoryMissionAndExpiredAndUpcomingStatuses() throws Exception {
        User youssef = userRepository.findByEmail("youssef@ecochallenge.local").orElseThrow();
        User moderator = userRepository.findByEmail("moderator@ecochallenge.local").orElseThrow();

        Map<String, Object> expired = missionService.create(mission("MISSION_EXPIRED", "APPROVED_PARTICIPATIONS", 1,
                10, 5, null, LocalDate.now().minusDays(10), LocalDate.now().minusDays(1), null));
        assertEquals("EXPIRED", expired.get("status"));
        Map<String, Object> upcoming = missionService.create(mission("MISSION_UPCOMING", "APPROVED_PARTICIPATIONS", 1,
                10, 5, null, LocalDate.now().plusDays(1), LocalDate.now().plusDays(10), null));
        assertEquals("UPCOMING", upcoming.get("status"));
        // Missions expirées ou à venir ne progressent pas.
        missionService.recomputeForUser(youssef.getId());
        assertTrue(missionRepository.userProgress(youssef.getId()).stream()
                .noneMatch(p -> "MISSION_EXPIRED".equals(p.get("code")) || "MISSION_UPCOMING".equals(p.get("code"))));

        // Mission catégorie Eau (id=4) : Youssef n'a encore aucune participation approuvée Eau.
        missionService.create(mission("MISSION_EAU", "CATEGORY_PARTICIPATIONS", 1,
                20, 15, null, LocalDate.now().minusDays(1), LocalDate.now().plusDays(5), 4L));
        Map<String, Object> eau = missionRepository.findByCode("MISSION_EAU");
        assertEquals(0, missionRepository.computeProgress(youssef.getId(), eau));
        submitAndApprove(youssef, moderator, 5L, "Douche courte pour la mission eau");
        assertEquals(1, missionRepository.computeProgress(youssef.getId(), eau));
        assertNotNull(missionRepository.userProgressForMission(((Number) eau.get("id")).longValue(), youssef.getId())
                .get("completed_at"));
    }

    @Test
    void missionEndpointsExposeOnlyAuthorizedOperations() throws Exception {
        String adminToken = login("admin@ecochallenge.local");
        String participantToken = login("ali@ecochallenge.local");

        MissionRequest req = mission("HTTP_MISSION", "POINTS_EARNED", 200, 30, 10, null,
                LocalDate.now(), LocalDate.now().plusDays(3), null);
        mvc.perform(post("/api/v1/admin/missions").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(req)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));

        mvc.perform(post("/api/v1/admin/missions").header("Authorization", "Bearer " + participantToken)
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/missions")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.code=='HTTP_MISSION')]").exists())
                .andExpect(jsonPath("$.totalElements").isNumber());
        mvc.perform(get("/api/missions")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='HTTP_MISSION')]").exists());
        mvc.perform(get("/api/v1/me/missions").header("Authorization", "Bearer " + participantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.code=='HTTP_MISSION' && @.progress==130 && @.completed==false)]").exists());
    }

    private String login(String email) throws Exception {
        String body = mapper.writeValueAsString(Map.of("email", email, "password", "Password123!"));
        String res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("token").asText();
    }
}
