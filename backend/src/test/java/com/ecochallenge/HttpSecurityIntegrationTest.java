package com.ecochallenge;

import com.ecochallenge.dto.request.LoginRequest;
import com.ecochallenge.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** LOT 1/LOT 5 : vérifications HTTP réelles des 401/403, rôles, propriété et en-têtes média. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HttpSecurityIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired AuthService authService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String admin;
    private String moderator;
    private String ali;
    private String sara;

    private String token(String email) {
        LoginRequest req = new LoginRequest();
        req.setEmail(email);
        req.setPassword("Password123!");
        return "Bearer " + authService.login(req).getToken();
    }

    @BeforeEach
    void setUp() throws Exception {
        admin = token("admin@ecochallenge.local");
        moderator = token("moderator@ecochallenge.local");
        ali = token("ali@ecochallenge.local");
        sara = token("sara@ecochallenge.local");
        // Fichier de preuve seed pour tester le téléchargement sécurisé.
        // Le chargeur refuse les chemins imbriqués : on utilise un nom plat et on aligne la DB de test.
        Path dir = Path.of("./test-uploads");
        Files.createDirectories(dir);
        Files.write(dir.resolve("tri-ali-http.jpg"), new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1});
        jdbc.update("UPDATE participation_media SET file_path=? WHERE id=1", "tri-ali-http.jpg");
    }

    private void assertUnauthorized(MockHttpServletResponse res) throws Exception {
        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("\"status\":401"));
        assertTrue(res.getContentAsString().contains("\"path\":\""));
        assertTrue(res.getContentAsString().contains("\"timestamp\":\""));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401Json() throws Exception {
        assertUnauthorized(mvc.perform(get("/api/users")).andReturn().getResponse());
        assertUnauthorized(mvc.perform(get("/api/me/points")).andReturn().getResponse());
        assertUnauthorized(mvc.perform(get("/api/favorites")).andReturn().getResponse());
    }

    @Test
    void invalidTokenReturns401Json() throws Exception {
        assertUnauthorized(mvc.perform(get("/api/users").header("Authorization", "Bearer not-a-jwt")).andReturn().getResponse());
    }

    @Test
    void participantCannotAccessAdminDashboardButModeratorCan() throws Exception {
        mvc.perform(get("/api/admin/dashboard").header("Authorization", ali))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
        mvc.perform(get("/api/admin/dashboard").header("Authorization", moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users").exists());
        mvc.perform(get("/api/admin/dashboard").header("Authorization", admin))
                .andExpect(status().isOk());
    }

    @Test
    void adminOnlyUserListAndRoleManagement() throws Exception {
        mvc.perform(get("/api/users").header("Authorization", ali)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/users").header("Authorization", moderator)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").header("Authorization", admin)).andExpect(status().isOk());
    }

    @Test
    void userDetailsAreRestrictedToOwnerOrAdmin() throws Exception {
        mvc.perform(get("/api/users/3").header("Authorization", ali)).andExpect(status().isOk());
        mvc.perform(get("/api/users/3").header("Authorization", sara)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/3").header("Authorization", admin)).andExpect(status().isOk());
    }

    @Test
    void changePasswordRejectsWrongOldPassword() throws Exception {
        String body = "{\"oldPassword\":\"WrongPassword!\",\"newPassword\":\"NewPassword123!\"}";
        mvc.perform(post("/api/users/me/change-password").header("Authorization", ali)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void notificationCreationIsAdminOnly() throws Exception {
        mvc.perform(post("/api/notifications").header("Authorization", ali)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":3,\"type\":\"INFO\",\"title\":\"Test\",\"message\":\"Test\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/notifications").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":3,\"type\":\"INFO\",\"title\":\"Test\",\"message\":\"Test\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void mediaEndpointEnforcesOwnershipAndNosniff() throws Exception {
        mvc.perform(get("/api/participations/1/media/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/participations/1/media/1").header("Authorization", sara)).andExpect(status().isForbidden());
        mvc.perform(get("/api/participations/1/media/9999").header("Authorization", ali)).andExpect(status().isNotFound());
        mvc.perform(get("/api/participations/1/media/1").header("Authorization", ali))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Type", "image/jpeg"));
    }

    @Test
    void selfEndpointsRequireAuthenticationAndReturnUniformErrors() throws Exception {
        mvc.perform(get("/api/me/progression")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/stats").header("Authorization", ali)).andExpect(status().isOk());
        mvc.perform(get("/api/me/points/history").header("Authorization", ali)).andExpect(status().isOk());
        mvc.perform(get("/api/notifications/unread-count").header("Authorization", ali))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").exists());
    }
}
