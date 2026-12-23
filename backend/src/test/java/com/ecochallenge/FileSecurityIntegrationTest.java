package com.ecochallenge;

import com.ecochallenge.exception.BadRequestException;
import com.ecochallenge.exception.NotFoundException;
import com.ecochallenge.model.User;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.service.FileStorageService;
import com.fasterxml.jackson.databind.JsonNode;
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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** LOT G : contrôle serveur des preuves (taille, magie, nom aléatoire, traversal, accès et MIME). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FileSecurityIntegrationTest {

    @Autowired FileStorageService storage;
    @Autowired UserRepository userRepository;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private static byte[] withHeader(byte[] magic, int size) {
        byte[] out = new byte[size];
        System.arraycopy(magic, 0, out, 0, magic.length);
        return out;
    }

    private static byte[] jpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0, 0, 0, 1};
    }

    private String login(String email) throws Exception {
        String body = mapper.writeValueAsString(Map.of("email", email, "password", "Password123!"));
        String res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("token").asText();
    }

    @Test
    void allowedTypesAreDetectedByMagicAndStoredWithRandomName() throws Exception {
        Object[][] cases = {
                {"image/jpeg", ".jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}},
                {"image/png", ".png", new byte[]{(byte) 0x89, 'P', 'N', 'G'}},
                {"image/gif", ".gif", new byte[]{'G', 'I', 'F', '8', '9', 'a'}},
                {"image/webp", ".webp", new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'}},
                {"application/pdf", ".pdf", new byte[]{'%', 'P', 'D', 'F', '-', '1', '.', '4'}}
        };
        for (Object[] c : cases) {
            String mime = (String) c[0];
            String ext = (String) c[1];
            byte[] magic = (byte[]) c[2];
            MockMultipartFile file = new MockMultipartFile("files", "preuve-utilisateur.jpg", mime, withHeader(magic, 64));
            FileStorageService.StoredFile stored = storage.store(file);
            try {
                assertTrue(stored.storedName().matches("[0-9a-f]{32}" + ext.replace(".", "\\.")),
                        "Nom aléatoire attendu pour " + mime + " : " + stored.storedName());
                assertNotEquals(file.getOriginalFilename(), stored.storedName());
                assertEquals(mime, stored.contentType());
                assertEquals(mime, storage.detectStoredContentType(stored.storedName()));
                assertTrue(storage.loadAsResource(stored.storedName()).exists());
            } finally {
                storage.deleteQuietly(stored.storedName());
            }
        }

        // Limite exacte de 5 Mo acceptée, un octet au-delà refusé.
        MockMultipartFile atLimit = new MockMultipartFile("files", "limite.jpg", "image/jpeg", withHeader(jpeg(), 5 * 1024 * 1024));
        FileStorageService.StoredFile stored = storage.store(atLimit);
        try {
            assertEquals("image/jpeg", stored.contentType());
        } finally {
            storage.deleteQuietly(stored.storedName());
        }
    }

    @Test
    void oversizedFakeFilesAndSpoofedMimeAreRejected() {
        MockMultipartFile tooBig = new MockMultipartFile("files", "gros.jpg", "image/jpeg", withHeader(jpeg(), 5 * 1024 * 1024 + 1));
        assertThrows(BadRequestException.class, () -> storage.store(tooBig));

        MockMultipartFile fakeJpeg = new MockMultipartFile("files", "script.jpg", "image/jpeg",
                "<html><script>alert(1)</script></html>".getBytes());
        assertThrows(BadRequestException.class, () -> storage.store(fakeJpeg));

        MockMultipartFile spoofed = new MockMultipartFile("files", "photo.png", "image/png",
                withHeader(jpeg(), 64));
        assertThrows(BadRequestException.class, () -> storage.store(spoofed));

        MockMultipartFile empty = new MockMultipartFile("files", "vide.jpg", "image/jpeg", new byte[0]);
        assertThrows(BadRequestException.class, () -> storage.store(empty));
    }

    @Test
    void pathTraversalIsNeutralizedOnUploadAndDownload() throws Exception {
        MockMultipartFile traversal = new MockMultipartFile("files", "../../evil/../../passwd.jpg",
                "image/jpeg", withHeader(jpeg(), 64));
        FileStorageService.StoredFile stored = storage.store(traversal);
        try {
            assertEquals("passwd.jpg", stored.originalName());
            assertTrue(stored.storedName().matches("[0-9a-f]{32}\\.jpg"));
            assertFalse(stored.storedName().contains(".."));
            assertFalse(stored.storedName().contains("/"));
            assertFalse(stored.storedName().contains("\\"));
        } finally {
            storage.deleteQuietly(stored.storedName());
        }

        assertThrows(NotFoundException.class, () -> storage.loadAsResource("../../test-schema.sql"));
        assertThrows(NotFoundException.class, () -> storage.loadAsResource("..\\test-schema.sql"));
        assertThrows(NotFoundException.class, () -> storage.loadAsResource("/etc/passwd"));
        assertThrows(NotFoundException.class, () -> storage.loadAsResource(""));
    }

    @Test
    void httpUploadAndMediaDownloadEnforceOwnershipDisabledAccountAndMime() throws Exception {
        String sara = login("sara@ecochallenge.local");
        String ali = login("ali@ecochallenge.local");
        MockMultipartFile proof = new MockMultipartFile("files", "../../attachement.jpg", "image/jpeg", withHeader(jpeg(), 64));

        String body = mvc.perform(multipart("/api/challenges/2/participations")
                        .file(proof)
                        .param("description", "Preuve securisee")
                        .header("Authorization", "Bearer " + sara))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode media = mapper.readTree(body).get("media").get(0);
        String url = media.get("url").asText();
        assertEquals("attachement.jpg", media.get("fileName").asText());
        assertEquals("image/jpeg", media.get("fileType").asText());

        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).header("Authorization", "Bearer " + ali)).andExpect(status().isForbidden());
        mvc.perform(get(url).header("Authorization", "Bearer " + sara))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")));

        // Compte désactivé :JwtAuthFilter rejette le token immédiatement.
        User saraEntity = userRepository.findByEmail("sara@ecochallenge.local").orElseThrow();
        userRepository.setEnabled(saraEntity.getId(), false);
        try {
            mvc.perform(get(url).header("Authorization", "Bearer " + sara)).andExpect(status().isUnauthorized());
        } finally {
            userRepository.setEnabled(saraEntity.getId(), true);
        }
    }
}
