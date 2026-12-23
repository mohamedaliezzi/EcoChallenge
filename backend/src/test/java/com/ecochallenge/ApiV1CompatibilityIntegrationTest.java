package com.ecochallenge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** LOT F : versionnement /api/v1/** sans rupture des routes historiques /api/**. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiV1CompatibilityIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private JsonNode json(String url, String token) throws Exception {
        var req = get(url);
        if (token != null) req.header("Authorization", "Bearer " + token);
        String body = mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private String login(String email, String prefix) throws Exception {
        String body = mapper.writeValueAsString(Map.of("email", email, "password", "Password123!"));
        String res = mvc.perform(post(prefix + "/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("token").asText();
    }

    /** Compare le contenu d'une liste legacy à la page v1 sans dépendre de l'ordre. */
    private void assertSameContent(String legacyUrl, String v1Url, String token) throws Exception {
        JsonNode legacy = json(legacyUrl, token);
        JsonNode v1 = json(v1Url, token);
        assertTrue(legacy.isArray(), legacyUrl + " doit rester un tableau");
        assertTrue(v1.has("content") && v1.has("totalElements") && v1.has("totalPages")
                        && v1.has("page") && v1.has("size") && v1.has("sort"),
                v1Url + " doit exposer le contrat de pagination complet");
        assertEquals(legacy.size(), v1.get("totalElements").asInt(), v1Url);
        assertEquals(legacy.size(), v1.get("content").size(), v1Url);
        List<String> a = new ArrayList<>();
        legacy.forEach(n -> a.add(n.toString()));
        List<String> b = new ArrayList<>();
        v1.get("content").forEach(n -> b.add(n.toString()));
        a.sort(String::compareTo);
        b.sort(String::compareTo);
        assertEquals(a, b, v1Url + " doit renvoyer exactement les mêmes éléments que " + legacyUrl);
    }

    private void assertSameObject(String legacyUrl, String v1Url, String token) throws Exception {
        assertEquals(json(legacyUrl, token), json(v1Url, token), v1Url + " doit être équivalent à " + legacyUrl);
    }

    @Test
    void v1AuthAndLegacyLoginAreInterchangeable() throws Exception {
        String legacyToken = login("ali@ecochallenge.local", "/api/");
        String v1Token = login("ali@ecochallenge.local", "/api/v1/");
        assertFalse(legacyToken.isBlank());
        assertFalse(v1Token.isBlank());
        assertSameObject("/api/auth/me", "/api/v1/auth/me", legacyToken);
        assertSameObject("/api/auth/me", "/api/v1/auth/me", v1Token);
    }

    @Test
    void v1PublicCatalogsMatchLegacyContracts() throws Exception {
        String ali = login("ali@ecochallenge.local", "/api/");
        String admin = login("admin@ecochallenge.local", "/api/");
        assertSameObject("/api/categories", "/api/v1/categories", null);
        assertSameContent("/api/teams", "/api/v1/teams", null);
        assertSameContent("/api/challenges", "/api/v1/challenges", null);
        assertSameContent("/api/leaderboard", "/api/v1/leaderboard", null);
        assertSameContent("/api/leaderboard/teams?period=all", "/api/v1/leaderboard/teams?period=all", null);
        assertSameContent("/api/rewards", "/api/v1/rewards", null);
        assertSameObject("/api/challenges/1", "/api/v1/challenges/1", null);
        assertSameContent("/api/badges", "/api/v1/gamification/badges", ali);
        assertSameContent("/api/badges", "/api/v1/badges", ali);
        assertSameContent("/api/admin/impact/factors", "/api/v1/impact/factors", admin);
    }

    @Test
    void v1AuthenticatedDomainsMatchLegacyContracts() throws Exception {
        String ali = login("ali@ecochallenge.local", "/api/");
        String admin = login("admin@ecochallenge.local", "/api/");

        assertSameObject("/api/users/me", "/api/v1/users/me", ali);
        assertSameContent("/api/users", "/api/v1/users", admin);
        assertSameObject("/api/me/progression", "/api/v1/gamification/levels", ali);
        assertSameObject("/api/me/streak", "/api/v1/gamification/streaks", ali);
        assertSameObject("/api/me/stats", "/api/v1/gamification/stats", ali);
        assertSameObject("/api/me/points", "/api/v1/me/points", ali);
        assertSameObject("/api/me/impact", "/api/v1/impact/me", ali);
        assertSameContent("/api/me/xp", "/api/v1/me/xp", ali);
        assertSameContent("/api/me/badges", "/api/v1/gamification/me/badges", ali);
        assertSameContent("/api/me/impact/history", "/api/v1/impact/history", ali);
        assertSameContent("/api/me/points/history", "/api/v1/me/points/history", ali);
        assertSameObject("/api/favorites", "/api/v1/favorites", ali);
        assertSameContent("/api/notifications", "/api/v1/notifications", ali);
        assertSameObject("/api/notifications/unread-count", "/api/v1/notifications/unread-count", ali);
        assertSameObject("/api/participations/me", "/api/v1/participations/me", ali);
        assertSameObject("/api/admin/dashboard", "/api/v1/admin/dashboard", admin);
        assertSameObject("/api/admin/analytics", "/api/v1/admin/analytics", admin);
        assertSameContent("/api/admin/audit-logs", "/api/v1/admin/audit", admin);
        assertSameObject("/api/admin/participations/pending", "/api/v1/admin/moderation/pending", admin);
        assertSameContent("/api/admin/users", "/api/v1/admin/users", admin);
        assertSameContent("/api/rewards/admin/all", "/api/v1/rewards/admin/all", admin);
    }

    @Test
    void v1EnforcesSameAccessControlsAndNoInventedRoutes() throws Exception {
        String ali = login("ali@ecochallenge.local", "/api/");
        String admin = login("admin@ecochallenge.local", "/api/");

        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/gamification/levels")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/analytics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/analytics").header("Authorization", "Bearer " + ali))
                .andExpect(status().isForbidden());
        // Aucune route fictive créée pour satisfaire mécaniquement le versionnement.
        mvc.perform(get("/api/v1/unknown-resource").header("Authorization", "Bearer " + admin))
                .andExpect(status().isNotFound());
    }
}
