package com.ecochallenge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** LOT E : classement équipes par période sur point_transactions et pagination sécurisée. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LeaderboardPaginationIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    private JsonNode getJson(String url) throws Exception {
        String body = mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private int pointsOf(JsonNode node, String teamName) {
        JsonNode rows = node.isArray() ? node : node.get("content");
        for (JsonNode row : rows) {
            if (teamName.equals(row.get("name").asText())) return row.get("points").asInt();
        }
        throw new AssertionError("Team not found: " + teamName);
    }

    @Test
    void teamLeaderboardUsesPointTransactionsAndPeriodFilters() throws Exception {
        // Green Titans = Ali (user 3) + Youssef (user 5). Ajout d'un gain ancien (60 jours) et récent.
        jdbc.update("INSERT INTO point_transactions(user_id, amount, type, reference, description, created_at) " +
                "VALUES(3, 500, 'EARN', 'TEST_OLD', 'Ancien gain', DATE_SUB(NOW(), INTERVAL 60 DAY))");
        jdbc.update("INSERT INTO point_transactions(user_id, amount, type, reference, description, created_at) " +
                "VALUES(5, 70, 'EARN', 'TEST_RECENT', 'Gain recent', DATE_SUB(NOW(), INTERVAL 2 DAY))");

        JsonNode all = getJson("/api/leaderboard/teams?period=all");
        JsonNode month = getJson("/api/leaderboard/teams?period=month");
        JsonNode week = getJson("/api/leaderboard/teams?period=week");

        // Seed : Ali 130 + Youssef 60 = 190 ; +500 ancien +70 récent = 760 sur all, 260 sur month/week.
        assertEquals(760, pointsOf(all, "Green Titans"));
        assertEquals(260, pointsOf(month, "Green Titans"));
        assertEquals(260, pointsOf(week, "Green Titans"));
        assertEquals(50, pointsOf(all, "Eco Warriors"));

        JsonNode paged = getJson("/api/v1/leaderboard/teams?period=all&page=0&size=1&sort=name,asc");
        assertEquals(2, paged.get("totalElements").asInt());
        assertEquals(2, paged.get("totalPages").asInt());
        assertEquals(1, paged.get("content").size());
        assertEquals("Eco Warriors", paged.get("content").get(0).get("name").asText());
        assertEquals(0, paged.get("page").asInt());
        assertEquals(1, paged.get("size").asInt());
        assertEquals("name,asc", paged.get("sort").asText());
    }

    @Test
    void paginationContractAndWhitelistAreEnforcedWhilePreservingFilters() throws Exception {
        JsonNode users = getJson("/api/v1/leaderboard?period=all&page=1&size=2&sort=points,desc");
        assertEquals(5, users.get("totalElements").asInt());
        assertEquals(3, users.get("totalPages").asInt());
        assertEquals(2, users.get("content").size());
        assertEquals("points,desc", users.get("sort").asText());

        JsonNode challenges = getJson("/api/v1/challenges?difficulty=EASY&page=0&size=1&sort=points,asc");
        assertEquals(3, challenges.get("totalElements").asInt());
        assertEquals(3, challenges.get("totalPages").asInt());
        assertEquals(30, challenges.get("content").get(0).get("points").asInt());

        JsonNode rewards = getJson("/api/v1/rewards?page=0&size=2&sort=points_cost,desc");
        assertEquals(3, rewards.get("totalElements").asInt());
        assertEquals(200, rewards.get("content").get(0).get("points_cost").asInt());

        // Colonne hors whitelist / direction invalide / période invalide / taille hors bornes : 400.
        mvc.perform(get("/api/v1/leaderboard?sort=password,asc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/leaderboard?sort=points,sideways")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/leaderboard?size=101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/leaderboard/teams?period=year")).andExpect(status().isBadRequest());

        // Compatibilité : routes historiques renvoient une liste ; pagination opt-in si page/size présents.
        assertTrue(getJson("/api/leaderboard").isArray());
        assertTrue(getJson("/api/leaderboard/teams?period=week").isArray());
        assertEquals(2, getJson("/api/leaderboard?page=0&size=2").get("content").size());
    }
}
