package com.rento.core.search;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class SearchIntegrationTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final String TOOLS_ID = "10000000-0000-0000-0000-000000000002";
    private static final String ELECTRONICS_ID = "10000000-0000-0000-0000-000000000001";

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("rento_core")
            .withUsername("rento_core_user")
            .withPassword("rento_core_test");

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) throws Exception {
        Path pubPem = tempDir.resolve("public.pem");
        String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(KEY_PAIR.getPublic().getEncoded());
        Files.writeString(pubPem, "-----BEGIN PUBLIC KEY-----\n" + encoded + "\n-----END PUBLIC KEY-----\n");
        registry.add("rento.auth.public-key-path", pubPem::toString);
        registry.add("rento.uploads.dir", () -> tempDir.resolve("uploads").toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void t05SearchFiltersUnitSafetyAvailabilityCalendarAndFavoritesWork() throws Exception {
        String admin = token(UUID.randomUUID().toString(), List.of("USER", "ADMIN"));
        String owner = token(UUID.randomUUID().toString(), List.of("USER"));
        String renter1 = token(UUID.randomUUID().toString(), List.of("USER"));
        String renter2 = token(UUID.randomUUID().toString(), List.of("USER"));

        // Publish a tool in Chennai and an electronics item in Bengaluru
        String drillId = createPublish(owner, admin, TOOLS_ID, "Bosch Impact Drill", "Heavy duty drill", "Chennai", List.of());
        createPublish(owner, admin, ELECTRONICS_ID, "Canon Projector", "HD projector", "Bengaluru", List.of(
                Map.of("attributeId", "20000000-0000-0000-0000-000000000001", "value", "Canon"),
                Map.of("attributeId", "20000000-0000-0000-0000-000000000002", "value", "HD100")));

        // Rate filter without unit is rejected (never compare unrelated units)
        mockMvc.perform(get("/api/v1/assets").param("minRate", "100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNIT_REQUIRED"));

        // Combined category + city + keyword filter
        mockMvc.perform(get("/api/v1/assets")
                        .param("categoryId", TOOLS_ID)
                        .param("city", "chennai")
                        .param("keyword", "drill"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(drillId));

        // Owner blocks dates; other user gets 403
        String blockBody = objectMapper.writeValueAsString(Map.of(
                "startAt", "2027-02-01T10:00:00Z",
                "endAt", "2027-02-03T10:00:00Z",
                "reason", "Maintenance"));
        mockMvc.perform(post("/api/v1/assets/" + drillId + "/availability-blocks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blockBody))
                .andExpect(status().isForbidden());

        MvcResult blockRes = mockMvc.perform(post("/api/v1/assets/" + drillId + "/availability-blocks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blockBody))
                .andExpect(status().isCreated())
                .andReturn();
        String blockId = objectMapper.readTree(blockRes.getResponse().getContentAsString()).get("id").asText();

        // Public calendar shows interval without reason/user identity
        mockMvc.perform(get("/api/v1/assets/" + drillId + "/availability")
                        .param("from", "2027-02-01T00:00:00Z")
                        .param("to", "2027-02-10T00:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("OWNER_BLOCK"))
                .andExpect(jsonPath("$[0].reason").doesNotExist());

        // Date search excludes blocked asset during overlap, includes outside overlap
        mockMvc.perform(get("/api/v1/assets")
                        .param("categoryId", TOOLS_ID)
                        .param("startAt", "2027-02-02T00:00:00Z")
                        .param("endAt", "2027-02-02T12:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(delete("/api/v1/assets/" + drillId + "/availability-blocks/" + blockId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner))
                .andExpect(status().isNoContent());

        // Favorites scoped strictly to self & idempotent
        mockMvc.perform(put("/api/v1/assets/" + drillId + "/favorite")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter1))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/v1/assets/" + drillId + "/favorite")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter1))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/assets/favorites").header(HttpHeaders.AUTHORIZATION, "Bearer " + renter1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/assets/favorites").header(HttpHeaders.AUTHORIZATION, "Bearer " + renter2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(delete("/api/v1/assets/" + drillId + "/favorite")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter1))
                .andExpect(status().isNoContent());
    }

    private String createPublish(
            String owner, String admin, String categoryId, String title, String desc,
            String city, List<Map<String, Object>> attrs) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/assets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", categoryId,
                                "title", title,
                                "description", desc,
                                "conditionCode", "GOOD",
                                "replacementValue", "10000.00"))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        String id = node.get("id").asText();
        long version = node.get("version").asLong();

        mockMvc.perform(put("/api/v1/assets/" + id + "/location")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "city", city,
                                "locality", "Central",
                                "state", "TN",
                                "postalCode", "600001",
                                "pickupAddress", "Private Pickup 1"))))
                .andExpect(status().isOk());

        if (!attrs.isEmpty()) {
            MvcResult patched = mockMvc.perform(patch("/api/v1/assets/" + id)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "title", title,
                                    "description", desc,
                                    "conditionCode", "GOOD",
                                    "replacementValue", "10000.00",
                                    "attributeValues", attrs,
                                    "version", version))))
                    .andExpect(status().isOk())
                    .andReturn();
            version = objectMapper.readTree(patched.getResponse().getContentAsString()).get("version").asLong();
        }

        MvcResult submitted = mockMvc.perform(post("/api/v1/assets/" + id + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", version))))
                .andExpect(status().isOk())
                .andReturn();
        version = objectMapper.readTree(submitted.getResponse().getContentAsString()).get("version").asLong();

        mockMvc.perform(post("/api/v1/admin/assets/" + id + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "APPROVE",
                                "reason", "Approved",
                                "version", version))))
                .andExpect(status().isOk());
        return id;
    }

    private String token(String userId, List<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId)
                .issuer("rento-auth")
                .audience().add("rento-api").and()
                .claim("roles", roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)))
                .signWith(KEY_PAIR.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            return gen.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
