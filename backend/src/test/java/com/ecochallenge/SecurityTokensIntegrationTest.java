package com.ecochallenge;

import com.ecochallenge.dto.request.ChangePasswordRequest;
import com.ecochallenge.dto.request.ForgotPasswordRequest;
import com.ecochallenge.dto.request.LoginRequest;
import com.ecochallenge.dto.request.RefreshRequest;
import com.ecochallenge.dto.request.ResetPasswordRequest;
import com.ecochallenge.dto.request.UserStatusRequest;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.TokenRepository;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.security.JwtUtil;
import com.ecochallenge.service.InMemoryPasswordResetDelivery;
import com.ecochallenge.service.TokenService;
import com.ecochallenge.service.UserManagementService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** LOT C : parcours HTTP complets de refresh, rotation, révocation, désactivation et reset password. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityTokensIntegrationTest {

    private static final String TEST_SECRET = "test-only-secret-key-test-only-secret-key-1234";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired TokenService tokenService;
    @Autowired TokenRepository tokenRepository;
    @Autowired UserRepository userRepository;
    @Autowired InMemoryPasswordResetDelivery delivery;
    @Autowired UserManagementService userManagementService;

    private JsonNode login(String email, String password) throws Exception {
        String body = mapper.writeValueAsString(Map.of("email", email, "password", password));
        String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response);
    }

    private JsonNode postJson(String url, Object body) throws Exception {
        String response = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(body)))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response);
    }

    private void assertUniformError(String response, int status) throws Exception {
        JsonNode node = mapper.readTree(response);
        assertEquals(status, node.get("status").asInt());
        assertTrue(node.get("error").isTextual());
        assertTrue(node.has("timestamp"));
        assertTrue(node.has("message"));
        assertTrue(node.has("path"));
    }

    @Test
    void expiredAndTamperedAccessTokensAreRejectedWithUniform401() throws Exception {
        String expired = new JwtUtil(TEST_SECRET, 1).generateToken("ali@ecochallenge.local", 1);
        Thread.sleep(20);
        String res = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertUniformError(res, 401);

        JsonNode auth = login("ali@ecochallenge.local", "Password123!");
        String tampered = auth.get("token").asText() + "x";
        String res2 = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertUniformError(res2, 401);
    }

    @Test
    void validRefreshRotatesAndReuseRevokesFamily() throws Exception {
        JsonNode first = login("ali@ecochallenge.local", "Password123!");
        String refresh1 = first.get("refreshToken").asText();
        assertNotNull(refresh1);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + first.get("token").asText()))
                .andExpect(status().isOk());

        JsonNode second = postJson("/api/v1/auth/refresh", new RefreshRequest(refresh1));
        String refresh2 = second.get("refreshToken").asText();
        assertNotEquals(refresh1, refresh2);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + second.get("token").asText()))
                .andExpect(status().isOk());

        // Réutilisation de l'ancien refresh : 401 et révocation de toute la famille.
        var reused = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RefreshRequest(refresh1))))
                .andExpect(status().isUnauthorized()).andReturn();
        assertUniformError(reused.getResponse().getContentAsString(), 401);
        var after = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RefreshRequest(refresh2))))
                .andExpect(status().isUnauthorized()).andReturn();
        assertUniformError(after.getResponse().getContentAsString(), 401);
    }

    @Test
    void expiredRefreshIsRejected() throws Exception {
        JsonNode auth = login("ali@ecochallenge.local", "Password123!");
        User ali = userRepository.findByEmail("ali@ecochallenge.local").orElseThrow();
        String raw = new JwtUtil(TEST_SECRET, 60_000).generateOpaqueToken();
        tokenRepository.createRefreshToken(ali.getId(), JwtUtil.sha256Hex(raw),
                java.util.UUID.randomUUID().toString(), java.time.Instant.now().minusSeconds(60).getEpochSecond());
        var res = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RefreshRequest(raw))))
                .andExpect(status().isUnauthorized()).andReturn();
        assertUniformError(res.getResponse().getContentAsString(), 401);
        assertNotNull(auth.get("refreshToken"));
    }

    @Test
    void logoutRevokesAccessTokenAndRefreshToken() throws Exception {
        JsonNode auth = login("ali@ecochallenge.local", "Password123!");
        String access = auth.get("token").asText();
        String refresh = auth.get("refreshToken").asText();
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk());
        var res = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized()).andReturn();
        assertUniformError(res.getResponse().getContentAsString(), 401);
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RefreshRequest(refresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledAccountAndPasswordChangeInvalidateExistingTokens() throws Exception {
        JsonNode auth = login("ali@ecochallenge.local", "Password123!");
        String access = auth.get("token").asText();
        JsonNode admin = login("admin@ecochallenge.local", "Password123!");
        User ali = userRepository.findByEmail("ali@ecochallenge.local").orElseThrow();
        User adminUser = userRepository.findByEmail("admin@ecochallenge.local").orElseThrow();

        UserStatusRequest disable = new UserStatusRequest();
        disable.setEnabled(false);
        userManagementService.setEnabled(ali.getId(), disable, adminUser.getId());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized());
        assertNotNull(admin.get("token"));

        UserStatusRequest enable = new UserStatusRequest();
        enable.setEnabled(true);
        userManagementService.setEnabled(ali.getId(), enable, adminUser.getId());

        JsonNode fresh = login("ali@ecochallenge.local", "Password123!");
        String freshAccess = fresh.get("token").asText();
        ChangePasswordRequest change = new ChangePasswordRequest();
        change.setOldPassword("Password123!");
        change.setNewPassword("ChangedPassword123!");
        // Le contexte Security est positionné via le token courant.
        mvc.perform(post("/api/users/me/change-password")
                        .header("Authorization", "Bearer " + freshAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(change)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + freshAccess))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetFullFlowIsSingleUseAndRevokesTokens() throws Exception {
        JsonNode before = login("sara@ecochallenge.local", "Password123!");
        String oldAccess = before.get("token").asText();

        delivery.clear();
        var requested = mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new ForgotPasswordRequest("sara@ecochallenge.local"))))
                .andExpect(status().isOk()).andReturn();
        assertTrue(requested.getResponse().getContentAsString().contains("If the account exists"));
        String token = delivery.lastToken().orElseThrow();

        mvc.perform(get("/api/auth/validate-reset-token").param("token", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));

        ResetPasswordRequest reset = new ResetPasswordRequest();
        reset.setToken(token);
        reset.setNewPassword("ResetPassword123!");
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(reset)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + oldAccess))
                .andExpect(status().isUnauthorized());
        var reuse = mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(reset)))
                .andExpect(status().isBadRequest()).andReturn();
        assertUniformError(reuse.getResponse().getContentAsString(), 400);
        login("sara@ecochallenge.local", "ResetPassword123!");
    }

    @Test
    void participantCannotAccessAdminEndpoints() throws Exception {
        JsonNode auth = login("ali@ecochallenge.local", "Password123!");
        String access = auth.get("token").asText();
        var res = mvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden()).andReturn();
        assertUniformError(res.getResponse().getContentAsString(), 403);
        var resV1 = mvc.perform(get("/api/v1/admin/analytics").header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden()).andReturn();
        assertUniformError(resV1.getResponse().getContentAsString(), 403);
    }
}
