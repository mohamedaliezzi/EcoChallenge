package com.ecochallenge;

import com.ecochallenge.dto.request.MissionRequest;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.PointRepository;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.service.FileStorageService;
import com.ecochallenge.service.MissionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Contrats dont dépend l'application Android : inscription, révocation des jetons, récompenses de mission
 * par participant, motif de modération, galerie, équipe courante, recherche et défi du jour.
 * Volontairement hors transaction de test : la révocation doit être réellement validée en base.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AndroidAlignmentIntegrationTest {

    private static final String NEW_EMAIL = "nouveau.membre@ecochallenge.local";
    private static final String MISSION_CODE = "ALIGN_TWO_USERS";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired MissionService missionService;
    @Autowired UserRepository userRepository;
    @Autowired PointRepository pointRepository;
    @Autowired FileStorageService storage;

    @AfterEach
    void cleanup() {
        jdbc.update("UPDATE users u SET u.total_points = u.total_points - COALESCE((SELECT SUM(amount) FROM point_transactions pt " +
                "WHERE pt.user_id=u.id AND pt.description LIKE ?),0)", "%" + MISSION_CODE + "%");
        jdbc.update("UPDATE user_levels ul SET ul.xp_total = ul.xp_total - COALESCE((SELECT SUM(amount) FROM user_xp_transactions x " +
                "WHERE x.user_id=ul.user_id AND x.description LIKE ?),0)", "%" + MISSION_CODE + "%");
        jdbc.update("DELETE FROM point_transactions WHERE description LIKE ?", "%" + MISSION_CODE + "%");
        jdbc.update("DELETE FROM user_xp_transactions WHERE description LIKE ?", "%" + MISSION_CODE + "%");
        jdbc.update("DELETE FROM notifications WHERE message LIKE ?", "%" + MISSION_CODE + "%");
        jdbc.update("DELETE FROM missions WHERE code=?", MISSION_CODE);
        for (String path : jdbc.queryForList("SELECT file_path FROM challenge_media", String.class)) storage.deleteQuietly(path);
        jdbc.update("DELETE FROM challenge_media");
        jdbc.update("DELETE FROM users WHERE email=?", NEW_EMAIL);
    }

    private JsonNode json(String url, Object body, int status) throws Exception {
        return mapper.readTree(mvc.perform(post(url).header("X-Forwarded-For", "align-" + System.nanoTime())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                .andExpect(status().is(status)).andReturn().getResponse().getContentAsString());
    }

    private String bearer(String email) throws Exception {
        return "Bearer " + json("/api/auth/login", Map.of("email", email, "password", "Password123!"), 200).get("token").asText();
    }

    @Test
    void registrationReturnsAUsableSession() throws Exception {
        Map<String, String> body = Map.of("fullName", "Nouveau Membre", "email", NEW_EMAIL, "password", "Password123!", "city", "Sfax");
        JsonNode auth = json("/api/auth/register", body, 200);
        assertTrue(auth.get("user").get("id").asLong() > 0);
        assertEquals("PARTICIPANT", auth.get("user").get("roles").get(0).asText());
        mvc.perform(get("/api/me/points").header("Authorization", "Bearer " + auth.get("token").asText())).andExpect(status().isOk());
        json("/api/auth/refresh", Map.of("refreshToken", auth.get("refreshToken").asText()), 200);
        assertEquals("Email already in use", json("/api/auth/register", body, 400).get("message").asText());
    }

    @Test
    void registrationRequiresEightCharacterPassword() throws Exception {
        json("/api/auth/register", Map.of("fullName", "Court", "email", NEW_EMAIL, "password", "Abc123!"), 400);
    }

    @Test
    void refreshReuseRevokesTheFamilyDurably() throws Exception {
        String first = json("/api/auth/login", Map.of("email", "ali@ecochallenge.local", "password", "Password123!"), 200)
                .get("refreshToken").asText();
        String second = json("/api/auth/refresh", Map.of("refreshToken", first), 200).get("refreshToken").asText();
        json("/api/auth/refresh", Map.of("refreshToken", first), 401);
        // Le jeton encore valide de la famille doit être refusé : la révocation a survécu au 401.
        json("/api/auth/refresh", Map.of("refreshToken", second), 401);
    }

    @Test
    void missionRewardsAreGrantedToEveryParticipantOnce() {
        MissionRequest req = new MissionRequest();
        req.setCode(MISSION_CODE);
        req.setTitle("Mission " + MISSION_CODE);
        req.setDescription("Une participation validée");
        req.setMissionType("APPROVED_PARTICIPATIONS");
        req.setTargetValue(1);
        req.setXpReward(20);
        req.setPointsReward(15);
        missionService.create(req);
        for (String email : new String[]{"ali@ecochallenge.local", "sara@ecochallenge.local"}) {
            User before = userRepository.findByEmail(email).orElseThrow();
            int balance = pointRepository.balance(before.getId());
            missionService.recomputeForUser(before.getId());
            missionService.recomputeForUser(before.getId());
            assertEquals(balance + 15, pointRepository.balance(before.getId()), email);
            assertEquals(before.getTotalPoints() + 15, userRepository.findById(before.getId()).orElseThrow().getTotalPoints(), email);
        }
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM user_xp_transactions WHERE description LIKE ?",
                Integer.class, "%" + MISSION_CODE + "%"));
    }

    @Test
    void rejectionReasonIsReturnedToTheParticipant() throws Exception {
        String participant = json("/api/auth/register", Map.of("fullName", "Nouveau Membre", "email", NEW_EMAIL,
                "password", "Password123!"), 200).get("token").asText();
        String created = mvc.perform(multipart("/api/v1/participations").file(new MockMultipartFile("files", "p.jpg", "image/jpeg", JPEG))
                        .param("challengeId", "1").param("description", "Preuve floue").header("Authorization", "Bearer " + participant))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewComment").isEmpty())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong();
        mvc.perform(post("/api/admin/participations/" + id + "/reject").header("Authorization", bearer("moderator@ecochallenge.local"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"Photo illisible\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/participations/me").header("Authorization", "Bearer " + participant))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].reviewComment").value("Photo illisible"));
        mvc.perform(multipart("/api/v1/participations").header("Authorization", "Bearer " + participant)).andExpect(status().isBadRequest());
    }

    @Test
    void challengeMediaCanBeDownloadedFromItsUrl() throws Exception {
        String created = mvc.perform(multipart("/api/admin/challenges/1/media").file(new MockMultipartFile("file", "guide.jpg", "image/jpeg", JPEG))
                        .header("Authorization", bearer("admin@ecochallenge.local")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String url = mapper.readTree(created).get("url").asText();
        mvc.perform(get("/api/challenges/1/media")).andExpect(jsonPath("$.content[0].url").value(url));
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg")).andExpect(content().bytes(JPEG));
        mvc.perform(get(url.replace("/challenges/1/", "/challenges/2/"))).andExpect(status().isNotFound());
    }

    @Test
    void teamSearchAndDailyChallengeRoutes() throws Exception {
        String ali = bearer("ali@ecochallenge.local");
        mvc.perform(get("/api/me/team").header("Authorization", ali)).andExpect(status().isOk())
                .andExpect(jsonPath("$.team.members").isArray()).andExpect(jsonPath("$.role").isNotEmpty());
        mvc.perform(get("/api/me/team").header("Authorization", bearer("admin@ecochallenge.local")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.team").isEmpty());
        mvc.perform(get("/api/me/team")).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/users/search").param("q", "sara").header("Authorization", ali)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].full_name").isNotEmpty()).andExpect(jsonPath("$[0].in_team").exists())
                .andExpect(jsonPath("$[0].email").doesNotExist());
        mvc.perform(get("/api/users/search").param("q", "%%").header("Authorization", ali))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/users/search").param("q", "s").header("Authorization", ali)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/users/search").param("q", "sara")).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/challenges/daily")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
    }
}
