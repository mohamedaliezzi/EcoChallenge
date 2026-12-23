package com.ecochallenge;

import com.ecochallenge.security.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrats du Web Admin et du site vitrine : agrégats publics, contact, annonces ciblées, modération et récompenses. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WebExtensionsIntegrationTest {
    private static final String ADMIN = "admin@ecochallenge.local";
    private static final String MODERATOR = "moderator@ecochallenge.local";
    private static final String ALI = "ali@ecochallenge.local";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtUtil jwt;

    private JsonNode call(MockHttpServletRequestBuilder req, String email, Object body, int status) throws Exception {
        if (email != null) req.header("Authorization", "Bearer " + jwt.generateToken(email));
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        String out = mvc.perform(req).andExpect(status().is(status)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return out.isEmpty() ? null : mapper.readTree(out);
    }

    private long id(String email) { return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email); }

    @Test
    void publicDataIsAggregatedAndAnonymous() throws Exception {
        JsonNode stats = call(get("/api/v1/public/stats"), null, null, 200);
        assertEquals(jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE status='APPROVED'", Integer.class), stats.get("validatedActions").asInt());
        String all = stats + call(get("/api/v1/public/teams"), null, null, 200).toString() + call(get("/api/v1/public/progression"), null, null, 200);
        for (String personal : jdbc.queryForList("SELECT full_name FROM users UNION SELECT email FROM users", String.class))
            assertFalse(all.contains(personal), "Donnée personnelle exposée");
    }

    @Test
    void contactFormStoresHumansAndIgnoresBots() throws Exception {
        Map<String, String> human = Map.of("name", "Visiteur", "email", "visiteur@example.org", "subject", "Question", "message", "Comment rejoindre une équipe ?");
        Map<String, String> bot = Map.of("name", "Robot", "email", "robot@example.org", "subject", "Pub", "message", "Un message publicitaire", "website", "http://spam.example");
        call(post("/api/v1/public/contact").header("X-Forwarded-For", "contact-1"), null, human, 201);
        call(post("/api/v1/public/contact").header("X-Forwarded-For", "contact-1"), null, bot, 201);
        call(post("/api/v1/public/contact").header("X-Forwarded-For", "contact-1"), null, Map.of("name", "A", "email", "invalide", "subject", "S", "message", "Un message assez long"), 400);

        call(get("/api/v1/admin/contact-messages"), MODERATOR, null, 403);
        JsonNode list = call(get("/api/v1/admin/contact-messages").param("handled", "false"), ADMIN, null, 200);
        assertEquals(1, list.get("totalElements").asInt());
        long id = list.get("content").get(0).get("id").asLong();
        call(patch("/api/v1/admin/contact-messages/" + id).param("handled", "true"), ADMIN, null, 200);
        assertEquals(0, call(get("/api/v1/admin/contact-messages").param("handled", "false"), ADMIN, null, 200).get("totalElements").asInt());
    }

    @Test
    void broadcastReachesOnlyTheChosenAudienceAndRespectsPreferences() throws Exception {
        Map<String, Object> toAli = Map.of("audience", "USER", "targetId", id(ALI), "title", "Bravo", "message", "Merci pour votre action");
        assertEquals(1, call(post("/api/v1/admin/notifications/broadcast"), ADMIN, toAli, 200).get("recipients").asInt());
        jdbc.update("INSERT INTO user_notification_preferences(user_id,in_app_enabled) VALUES(?,FALSE) ON DUPLICATE KEY UPDATE in_app_enabled=FALSE", id(ALI));
        assertEquals(0, call(post("/api/v1/admin/notifications/broadcast"), ADMIN, toAli, 200).get("recipients").asInt());
        call(post("/api/v1/admin/notifications/broadcast"), ADMIN, Map.of("audience", "TEAM", "title", "T", "message", "M"), 400);
        call(post("/api/v1/admin/notifications/broadcast"), ALI, toAli, 403);
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='SEND_NOTIFICATION' AND actor_id=?", Integer.class, id(ADMIN)));
    }

    @Test
    void moderationSearchFiltersAndPaginates() throws Exception {
        JsonNode page = call(get("/api/v1/admin/moderation/search").param("status", "APPROVED").param("size", "1"), MODERATOR, null, 200);
        assertEquals(1, page.get("content").size());
        assertEquals(jdbc.queryForObject("SELECT COUNT(*) FROM participations WHERE status='APPROVED'", Integer.class), page.get("totalElements").asInt());
        assertFalse(page.get("content").get(0).get("reviewerName").asText().isEmpty());
        JsonNode mine = call(get("/api/v1/admin/moderation/search").param("userId", "" + id(ALI)), MODERATOR, null, 200);
        for (JsonNode p : mine.get("content")) assertEquals(id(ALI), p.get("userId").asLong());
        call(get("/api/v1/admin/moderation/search").param("status", "AUTRE"), MODERATOR, null, 400);
        call(get("/api/v1/admin/moderation/search"), ALI, null, 403);
    }

    @Test
    void rewardWindowIsEnforcedAndRedeemedRewardIsKept() throws Exception {
        jdbc.update("INSERT INTO point_transactions(user_id,amount,type,reference,description) VALUES(?,1000,'ADJUST','WEB-EXT-TEST','test')", id(ALI));
        String tomorrow = LocalDate.now().plusDays(1).toString(), yesterday = LocalDate.now().minusDays(1).toString();
        long future = call(post("/api/v1/rewards/admin"), ADMIN, Map.of("name", "Plus tard", "pointsCost", 1, "availableFrom", tomorrow), 201).get("id").asLong();
        call(post("/api/v1/rewards/" + future + "/redeem"), ALI, null, 400);
        assertFalse(call(get("/api/rewards"), null, null, 200).toString().contains("Plus tard"));
        call(post("/api/v1/rewards/admin"), ADMIN, Map.of("name", "Inversée", "pointsCost", 1, "availableFrom", tomorrow, "availableUntil", yesterday), 400);

        long open = call(post("/api/v1/rewards/admin"), ADMIN, Map.of("name", "Maintenant", "pointsCost", 1, "availableFrom", yesterday, "availableUntil", tomorrow, "conditions", "Une par personne"), 201).get("id").asLong();
        call(post("/api/v1/rewards/" + open + "/redeem"), ALI, null, 200);
        assertTrue(call(get("/api/v1/rewards/admin/redemptions"), ADMIN, null, 200).toString().contains("Maintenant"));
        call(delete("/api/v1/rewards/admin/" + open), ADMIN, null, 400);
        call(delete("/api/v1/rewards/admin/" + future), ADMIN, null, 200);
    }

    @Test
    void categoriesFollowDisplayOrderAndDraftsStayPrivate() throws Exception {
        long cat = call(post("/api/admin/categories"), ADMIN, Map.of("name", "AAA dernière", "sortOrder", 99), 200).get("id").asLong();
        JsonNode cats = call(get("/api/categories"), null, null, 200);
        assertEquals(cat, cats.get(cats.size() - 1).get("id").asLong());

        Map<String, Object> draft = Map.of("categoryId", cat, "title", "Brouillon secret", "description", "D", "points", 5, "difficulty", "EASY",
                "startDate", LocalDate.now().toString(), "endDate", LocalDate.now().toString(), "status", "DRAFT");
        long ch = call(post("/api/admin/challenges"), ADMIN, draft, 200).get("id").asLong();
        assertFalse(call(get("/api/challenges"), null, null, 200).toString().contains("Brouillon secret"));
        call(get("/api/challenges/" + ch), ALI, null, 404);
        assertTrue(call(get("/api/challenges"), ADMIN, null, 200).toString().contains("Brouillon secret"));
    }

    @Test
    void analyticsExposeTimelineFromRealData() throws Exception {
        for (String period : new String[]{"week", "month", "all"}) {
            JsonNode a = call(get("/api/v1/admin/analytics").param("period", period), MODERATOR, null, 200);
            assertEquals("all".equals(period) ? "month" : "day", a.get("timeline").get("unit").asText());
            assertTrue(a.has("topChallenges") && a.has("byCategory") && a.has("impact") && a.has("newUsers"));
        }
    }
}
