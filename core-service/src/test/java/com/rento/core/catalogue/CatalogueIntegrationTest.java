package com.rento.core.catalogue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.mock.web.MockMultipartFile;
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
class CatalogueIntegrationTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final byte[] MINIMAL_WEBP = new byte[]{
            'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '
    };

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
    void t03DynamicCategoriesAndTypedAttributesWorkWithoutSchemaChange() throws Exception {
        String adminToken = token(UUID.randomUUID().toString(), List.of("USER", "ADMIN"));
        String ownerToken = token(UUID.randomUUID().toString(), List.of("USER"));

        // Admin creates brand new category SPORTS with zero DB schema alterations
        MvcResult catRes = mockMvc.perform(post("/api/v1/admin/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "SPORTS",
                                "name", "Sports Gear",
                                "allowedUnits", List.of("HOUR", "DAY")))))
                .andExpect(status().isCreated())
                .andReturn();
        String sportsId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult attrRes = mockMvc.perform(post("/api/v1/admin/categories/" + sportsId + "/attributes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "sport",
                                "name", "Sport",
                                "valueType", "STRING",
                                "required", true,
                                "searchable", true,
                                "constraints", Map.of("maxLength", 50),
                                "position", 0))))
                .andExpect(status().isCreated())
                .andReturn();
        String sportAttrId = objectMapper.readTree(attrRes.getResponse().getContentAsString()).get("id").asText();

        // Owner creates asset in SPORTS category
        MvcResult assetRes = mockMvc.perform(post("/api/v1/assets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", sportsId,
                                "title", "Pro Cricket Kit",
                                "description", "Complete match cricket kit",
                                "conditionCode", "GOOD",
                                "replacementValue", "15000.00"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        JsonNode created = objectMapper.readTree(assetRes.getResponse().getContentAsString());
        String assetId = created.get("id").asText();
        long version = created.get("version").asLong();

        // Submit without required attribute fails
        mockMvc.perform(post("/api/v1/assets/" + assetId + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", version))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_REQUIRED_ATTRIBUTES"));

        // Patch with valid typed attribute, then submit succeeds
        MvcResult patched = mockMvc.perform(patch("/api/v1/assets/" + assetId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Pro Cricket Kit",
                                "description", "Complete match cricket kit",
                                "conditionCode", "GOOD",
                                "replacementValue", "15000.00",
                                "attributeValues", List.of(Map.of("attributeId", sportAttrId, "value", "Cricket")),
                                "version", version))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attributeValues[0].value").value("Cricket"))
                .andReturn();
        long v2 = objectMapper.readTree(patched.getResponse().getContentAsString()).get("version").asLong();

        mockMvc.perform(post("/api/v1/assets/" + assetId + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", v2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
    }

    @Test
    void t04OwnershipPrivacyImageValidationAndAdminModerationEnforced() throws Exception {
        String adminToken = token(UUID.randomUUID().toString(), List.of("USER", "ADMIN"));
        String ownerToken = token(UUID.randomUUID().toString(), List.of("USER"));
        String otherToken = token(UUID.randomUUID().toString(), List.of("USER"));

        String electronicsId = "10000000-0000-0000-0000-000000000001";
        MvcResult assetRes = mockMvc.perform(post("/api/v1/assets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", electronicsId,
                                "title", "Sony A7 IV Camera",
                                "description", "Full-frame mirrorless camera",
                                "conditionCode", "NEW",
                                "replacementValue", "180000.00"))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode created = objectMapper.readTree(assetRes.getResponse().getContentAsString());
        String assetId = created.get("id").asText();
        long version = created.get("version").asLong();

        // Add location with private pickup address
        mockMvc.perform(put("/api/v1/assets/" + assetId + "/location")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "city", "Chennai",
                                "locality", "Adyar",
                                "state", "Tamil Nadu",
                                "postalCode", "600020",
                                "pickupAddress", "Secret House 99"))))
                .andExpect(status().isOk());

        // Unpublished DRAFT stays 404 to guests and other users
        mockMvc.perform(get("/api/v1/assets/" + assetId)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/assets/" + assetId).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isNotFound());

        // Other user cannot upload image -> 403
        MockMultipartFile validWebp = new MockMultipartFile("image", "cam.webp", "image/webp", MINIMAL_WEBP);
        mockMvc.perform(multipart("/api/v1/assets/" + assetId + "/images")
                        .file(validWebp)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Fake image content rejected by magic bytes
        MockMultipartFile fake = new MockMultipartFile(
                "image", "fake.jpg", "image/jpeg", "not an image".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/assets/" + assetId + "/images")
                        .file(fake)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE_TYPE"));

        // Valid WebP accepted
        mockMvc.perform(multipart("/api/v1/assets/" + assetId + "/images")
                        .file(validWebp)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mimeType").value("image/webp"));

        // Populate required Electronics attributes (brand, model), submit, admin approve
        MvcResult patched = mockMvc.perform(patch("/api/v1/assets/" + assetId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Sony A7 IV Camera",
                                "description", "Full-frame mirrorless camera",
                                "conditionCode", "NEW",
                                "replacementValue", "180000.00",
                                "attributeValues", List.of(
                                        Map.of("attributeId", "20000000-0000-0000-0000-000000000001", "value", "Sony"),
                                        Map.of("attributeId", "20000000-0000-0000-0000-000000000002", "value", "A7 IV")),
                                "version", version))))
                .andExpect(status().isOk())
                .andReturn();
        long vAfterPatch = objectMapper.readTree(patched.getResponse().getContentAsString()).get("version").asLong();

        MvcResult submitted = mockMvc.perform(post("/api/v1/assets/" + assetId + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", vAfterPatch))))
                .andExpect(status().isOk())
                .andReturn();
        long vAfterSubmit = objectMapper.readTree(submitted.getResponse().getContentAsString()).get("version").asLong();

        mockMvc.perform(post("/api/v1/admin/assets/" + assetId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "APPROVE",
                                "reason", "Looks good",
                                "version", vAfterSubmit))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // Guest sees published asset WITHOUT private pickupAddress
        mockMvc.perform(get("/api/v1/assets/" + assetId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location.city").value("Chennai"))
                .andExpect(jsonPath("$.location.pickupAddress").doesNotExist());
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
