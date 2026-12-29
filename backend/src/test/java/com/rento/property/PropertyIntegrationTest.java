package com.rento.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.user.UserRepository;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "rento.jwt.secret=property-integration-test-secret-key-32-bytes",
        "rento.admin-seed.name=Rento Admin",
        "rento.admin-seed.email=admin@rento.test",
        "rento.admin-seed.password=AdminPass123"
})
class PropertyIntegrationTest {

    private static final byte[] MINIMAL_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
    };

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("rento")
            .withUsername("rento")
            .withPassword("rento_test");

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void uploadDirProperty(DynamicPropertyRegistry registry) {
        registry.add("rento.uploads.dir", () -> tempUploadDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PropertyRepository propertyRepository;

    @Autowired
    private PropertyImageRepository imageRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanup() {
        imageRepository.deleteAll();
        propertyRepository.deleteAll();
        userRepository.findAll().stream()
                .filter(user -> !"admin@rento.test".equalsIgnoreCase(user.getEmail()))
                .forEach(userRepository::delete);
    }

    @Test
    void ownerLifecycleAndUnpublishedPrivacyAndAdminDecisionAndReReviewOnEdit() throws Exception {
        Cookie ownerACookie = registerAndGetCookie("Owner A", "ownera@example.com", "OWNER");
        Cookie ownerBCookie = registerAndGetCookie("Owner B", "ownerb@example.com", "OWNER");
        Cookie tenantCookie = registerAndGetCookie("Tenant", "tenant@example.com", "TENANT");
        Cookie adminCookie = loginAndGetCookie("admin@rento.test", "AdminPass123");

        String createBody = samplePropertyJson("Sunny 2BHK", "Chennai", 2, "25000.00", "50000.00");
        MvcResult createResult = mockMvc.perform(post("/api/v1/properties")
                        .with(csrf())
                        .cookie(ownerACookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        long propertyId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Unpublished DRAFT listing stays private from public, tenant, and other owners
        mockMvc.perform(get("/api/v1/properties/" + propertyId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/properties/" + propertyId).cookie(tenantCookie))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/properties/" + propertyId).cookie(ownerBCookie))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/properties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Owner A can view own DRAFT listing
        mockMvc.perform(get("/api/v1/properties/" + propertyId).cookie(ownerACookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(propertyId));

        // Owner B cannot edit, submit, or archive Owner A's listing
        mockMvc.perform(put("/api/v1/properties/" + propertyId)
                        .with(csrf())
                        .cookie(ownerBCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/properties/" + propertyId + "/submit")
                        .with(csrf())
                        .cookie(ownerBCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/properties/" + propertyId + "/archive")
                        .with(csrf())
                        .cookie(ownerBCookie))
                .andExpect(status().isForbidden());

        // Owner A submits for review -> PENDING (still private)
        mockMvc.perform(post("/api/v1/properties/" + propertyId + "/submit")
                        .with(csrf())
                        .cookie(ownerACookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(get("/api/v1/properties/" + propertyId))
                .andExpect(status().isNotFound());

        // Tenant cannot approve/reject
        mockMvc.perform(post("/api/v1/admin/properties/" + propertyId + "/decision")
                        .with(csrf())
                        .cookie(tenantCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "APPROVE"))))
                .andExpect(status().isForbidden());

        // Admin approves -> PUBLISHED (now public)
        mockMvc.perform(post("/api/v1/admin/properties/" + propertyId + "/decision")
                        .with(csrf())
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "APPROVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
        mockMvc.perform(get("/api/v1/properties/" + propertyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Sunny 2BHK"));
        mockMvc.perform(get("/api/v1/properties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Editing a PUBLISHED listing returns it to PENDING
        String updatedBody = samplePropertyJson("Sunny 2BHK Renovated", "Chennai", 2, "27000.00", "50000.00");
        mockMvc.perform(put("/api/v1/properties/" + propertyId)
                        .with(csrf())
                        .cookie(ownerACookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(get("/api/v1/properties/" + propertyId))
                .andExpect(status().isNotFound());
    }

    @Test
    void imageUploadValidatesContentTypeSizeAndCountAndOwnership() throws Exception {
        Cookie ownerACookie = registerAndGetCookie("Owner Img A", "imga@example.com", "OWNER");
        Cookie ownerBCookie = registerAndGetCookie("Owner Img B", "imgb@example.com", "OWNER");

        MvcResult createResult = mockMvc.perform(post("/api/v1/properties")
                        .with(csrf())
                        .cookie(ownerACookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(samplePropertyJson("Photo Home", "Bengaluru", 3, "35000.00", "70000.00")))
                .andExpect(status().isCreated())
                .andReturn();
        long propertyId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Owner B cannot upload image to Owner A's listing
        MockMultipartFile validPng = new MockMultipartFile("file", "photo.png", "image/png", MINIMAL_PNG);
        mockMvc.perform(multipart("/api/v1/properties/" + propertyId + "/images")
                        .file(validPng)
                        .with(csrf())
                        .cookie(ownerBCookie))
                .andExpect(status().isForbidden());

        // Fake image content disguised with .jpg extension is rejected
        MockMultipartFile fakeJpg = new MockMultipartFile(
                "file", "evil.jpg", "image/jpeg", "not really an image".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/properties/" + propertyId + "/images")
                        .file(fakeJpg)
                        .with(csrf())
                        .cookie(ownerACookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE_TYPE"));

        // File > 5 MB rejected
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(MINIMAL_PNG, 0, oversized, 0, MINIMAL_PNG.length);
        MockMultipartFile largePng = new MockMultipartFile("file", "big.png", "image/png", oversized);
        mockMvc.perform(multipart("/api/v1/properties/" + propertyId + "/images")
                        .file(largePng)
                        .with(csrf())
                        .cookie(ownerACookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));

        // Upload 8 valid PNGs -> OK, 9th rejected
        for (int i = 0; i < 8; i++) {
            MvcResult uploadResult = mockMvc.perform(multipart("/api/v1/properties/" + propertyId + "/images")
                            .file(validPng)
                            .with(csrf())
                            .cookie(ownerACookie))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.position").value(i))
                    .andReturn();
            if (i == 0) {
                JsonNode node = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
                String url = node.get("url").asText();
                assertThat(url).startsWith("/api/v1/properties/" + propertyId + "/images/");
                // Image of DRAFT listing stays private
                mockMvc.perform(get(url)).andExpect(status().isNotFound());
                mockMvc.perform(get(url).cookie(ownerACookie)).andExpect(status().isOk());
            }
        }

        mockMvc.perform(multipart("/api/v1/properties/" + propertyId + "/images")
                        .file(validPng)
                        .with(csrf())
                        .cookie(ownerACookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MAX_IMAGES_REACHED"));
    }

    private Cookie registerAndGetCookie(String name, String email, String role) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", name,
                "email", email,
                "password", "StrongPass1",
                "role", role
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getCookie("rento_auth");
    }

    private Cookie loginAndGetCookie(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "password", password
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("rento_auth");
    }

    private String samplePropertyJson(
            String title, String city, int bedrooms, String rent, String deposit) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "title", title,
                "description", "Spacious home near metro station with natural light.",
                "city", city,
                "address", "42 Anna Nagar Main Road",
                "type", "APARTMENT",
                "bedrooms", bedrooms,
                "monthlyRent", rent,
                "deposit", deposit
        ));
    }
}
