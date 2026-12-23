package com.ecochallenge;

import com.ecochallenge.service.FileStorageService;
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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** LOT I : vérifie les extensions P2 réelles (saisons, préférences/consentement, invitations, médias). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class P2ExtensionsIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired FileStorageService storage;

    @AfterEach
    void cleanup() {
        for (String path : jdbc.queryForList("SELECT file_path FROM challenge_media", String.class)) {
            storage.deleteQuietly(path);
        }
        jdbc.update("DELETE FROM challenge_media");
        jdbc.update("DELETE FROM season_rankings");
        jdbc.update("DELETE FROM seasons WHERE code='SEASON_P2'");
        jdbc.update("DELETE FROM team_invitations");
        jdbc.update("DELETE FROM team_members WHERE team_id=1 AND user_id=2");
        jdbc.update("DELETE FROM audit_logs WHERE action IN ('INVITE_TEAM','ACCEPT_TEAM_INVITATION','DECLINE_TEAM_INVITATION')");
        jdbc.update("DELETE FROM user_notification_preferences");
    }

    private String login(String email) throws Exception {
        String body = mapper.writeValueAsString(Map.of("email", email, "password", "Password123!"));
        String res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("token").asText();
    }

    @Test
    void seasonsRankingIsComputedFromRealTransactionsAndAdminOnly() throws Exception {
        String admin = login("admin@ecochallenge.local");
        String ali = login("ali@ecochallenge.local");

        String seasonBody = mapper.writeValueAsString(Map.of(
                "code", "SEASON_P2", "name", "Saison P2",
                "startDate", "2026-01-01", "endDate", "2026-12-31"));
        mvc.perform(post("/api/v1/admin/seasons").header("Authorization", "Bearer " + ali)
                        .contentType(MediaType.APPLICATION_JSON).content(seasonBody))
                .andExpect(status().isForbidden());

        String created = mvc.perform(post("/api/v1/admin/seasons").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(seasonBody))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long seasonId = mapper.readTree(created).get("id").asLong();

        mvc.perform(get("/api/v1/seasons")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].code").value("SEASON_P2"));
        mvc.perform(get("/api/v1/seasons?sort=endDate,desc&page=0&size=10")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/seasons?sort=id;DROP")).andExpect(status().isBadRequest());

        String ranking = mvc.perform(get("/api/v1/seasons/" + seasonId + "/ranking?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].user_id").value(3))
                .andExpect(jsonPath("$.content[0].points").value(130))
                .andReturn().getResponse().getContentAsString();
        JsonNode top = mapper.readTree(ranking).get("content").get(0);
        assertEquals(1, top.get("rank").asInt());
        assertFalse(top.has("email"), "Le classement ne divulgue pas les emails");
        assertFalse(top.has("password_hash"));
    }

    @Test
    void notificationPreferencesRecordConsentWithoutFictitiousPushDelivery() throws Exception {
        String ali = login("ali@ecochallenge.local");
        mvc.perform(get("/api/v1/notifications/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications/preferences").header("Authorization", "Bearer " + ali))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.push_enabled").value(false))
                .andExpect(jsonPath("$.push_delivery_enabled").value(false));

        String body = mapper.writeValueAsString(Map.of(
                "inAppEnabled", true, "pushEnabled", true, "emailEnabled", false));
        mvc.perform(put("/api/v1/notifications/preferences").header("Authorization", "Bearer " + ali)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.push_enabled").value(true))
                .andExpect(jsonPath("$.push_consent_at").isNotEmpty())
                .andExpect(jsonPath("$.push_delivery_enabled").value(false));

        String revoked = mapper.writeValueAsString(Map.of(
                "inAppEnabled", true, "pushEnabled", false, "emailEnabled", true));
        mvc.perform(put("/api/v1/notifications/preferences").header("Authorization", "Bearer " + ali)
                        .contentType(MediaType.APPLICATION_JSON).content(revoked))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.push_enabled").value(false))
                .andExpect(jsonPath("$.push_consent_at").isEmpty())
                .andExpect(jsonPath("$.email_enabled").value(true))
                .andExpect(jsonPath("$.push_delivery_enabled").value(false));
    }

    @Test
    void teamInvitationsEnforceOwnershipAndUniqueMembership() throws Exception {
        String ali = login("ali@ecochallenge.local");   // owner team 1
        String sara = login("sara@ecochallenge.local"); // owner team 2
        String youssef = login("youssef@ecochallenge.local"); // member team 1
        String moderator = login("moderator@ecochallenge.local"); // invité sans équipe

        // Youssef n'est pas propriétaire : refus.
        mvc.perform(post("/api/v1/teams/1/invitations?inviteeId=2").header("Authorization", "Bearer " + youssef))
                .andExpect(status().isForbidden());
        // Sara appartient déjà à une équipe : refus.
        mvc.perform(post("/api/v1/teams/1/invitations?inviteeId=4").header("Authorization", "Bearer " + ali))
                .andExpect(status().isBadRequest());

        String created = mvc.perform(post("/api/v1/teams/1/invitations?inviteeId=2")
                        .header("Authorization", "Bearer " + ali))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        long invitationId = mapper.readTree(created).get("id").asLong();

        mvc.perform(get("/api/v1/teams/invitations/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/teams/invitations/mine").header("Authorization", "Bearer " + moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        mvc.perform(post("/api/v1/teams/invitations/" + invitationId + "/respond")
                        .header("Authorization", "Bearer " + youssef)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accept\":true}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/teams/invitations/" + invitationId + "/respond")
                        .header("Authorization", "Bearer " + moderator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accept\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(post("/api/v1/teams/invitations/" + invitationId + "/respond")
                        .header("Authorization", "Bearer " + moderator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accept\":true}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void challengeMediaUsesSameFileValidationAndIsPubliclyReadable() throws Exception {
        String admin = login("admin@ecochallenge.local");
        String ali = login("ali@ecochallenge.local");
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
        MockMultipartFile fake = new MockMultipartFile("file", "faux.jpg", "image/jpeg", "<html>x</html>".getBytes());
        MockMultipartFile valid = new MockMultipartFile("file", "guide.jpg", "image/jpeg", jpeg);

        mvc.perform(multipart("/api/v1/admin/challenges/1/media").file(valid)
                        .header("Authorization", "Bearer " + ali))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/v1/admin/challenges/1/media").file(fake)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/v1/admin/challenges/1/media").file(valid)
                        .param("caption", "Guide du tri")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.file_name").value("guide.jpg"));

        mvc.perform(get("/api/v1/challenges/1/media")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].file_name").value("guide.jpg"))
                .andExpect(jsonPath("$.content[0].file_type").value("image/jpeg"));
    }
}
