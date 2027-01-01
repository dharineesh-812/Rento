package com.rento.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.auth.repo.AuditLogRepository;
import com.rento.auth.repo.OutboxEventRepository;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
        "rento.seed.admin-email=admin@rento.test",
        "rento.seed.admin-name=Rento Admin",
        "rento.seed.admin-password=AdminPassphrase123",
        "rento.internal.core-secret=core-internal-test-secret",
        "rento.auth.login-max-attempts=5",
        "rento.auth.allowed-origin=http://localhost:5173"
})
class IdentityIntegrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("rento_auth")
            .withUsername("rento_auth_user")
            .withPassword("rento_auth_test");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    void t01RegisterUserDuplicateEmailAndWeakPasswordRejected() throws Exception {
        String registerBody = objectMapper.writeValueAsString(Map.of(
                "email", "asha@example.com",
                "displayName", "Asha",
                "password", "correct horse battery staple"
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.ownerVerification").value("UNVERIFIED"));

        // Duplicate email -> 409
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));

        // Password < 12 UTF-8 bytes -> 400
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "short@example.com",
                                "displayName", "Short",
                                "password", "short123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void t02RefreshRotationReuseDetectionCsrfOriginAndSuspensionAndVerification() throws Exception {
        // Register user
        String userBody = objectMapper.writeValueAsString(Map.of(
                "email", "ravi@example.com",
                "displayName", "Ravi",
                "password", "ravi secure passphrase"
        ));
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userBody))
                .andExpect(status().isCreated())
                .andReturn();
        String userId = objectMapper.readTree(reg.getResponse().getContentAsString()).get("id").asText();

        // Login as user
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ravi@example.com",
                                "password", "ravi secure passphrase"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        String accessToken = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        Cookie refresh1 = login.getResponse().getCookie("rento_refresh");
        Cookie csrf1 = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(refresh1).isNotNull();
        assertThat(refresh1.isHttpOnly()).isTrue();
        assertThat(csrf1).isNotNull();
        assertThat(csrf1.isHttpOnly()).isFalse();

        // /auth/me works with Bearer RS256 token
        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId));

        // Bad origin rejected on refresh
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refresh1, csrf1)
                        .header("X-CSRF-TOKEN", csrf1.getValue())
                        .header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_ORIGIN"));

        // Refresh rotates token
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refresh1, csrf1)
                        .header("X-CSRF-TOKEN", csrf1.getValue())
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        Cookie refresh2 = refreshRes.getResponse().getCookie("rento_refresh");
        Cookie csrf2 = refreshRes.getResponse().getCookie("XSRF-TOKEN");
        assertThat(refresh2.getValue()).isNotEqualTo(refresh1.getValue());

        // Reusing old refresh1 triggers reuse detection and revokes the whole family
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refresh1, csrf2)
                        .header("X-CSRF-TOKEN", csrf2.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_REUSED"));

        // refresh2 is now revoked too!
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refresh2, csrf2)
                        .header("X-CSRF-TOKEN", csrf2.getValue()))
                .andExpect(status().isUnauthorized());

        // User submits synthetic verification
        MvcResult vrRes = mockMvc.perform(post("/api/v1/users/me/verification")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Synthetic demo verification"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        String vrId = objectMapper.readTree(vrRes.getResponse().getContentAsString()).get("id").asText();

        // Non-admin gets 403 on admin endpoints
        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden());

        // Admin logs in, approves verification, then suspends user
        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin@rento.test",
                                "password", "AdminPassphrase123"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode adminJson = objectMapper.readTree(adminLogin.getResponse().getContentAsString());
        String adminToken = adminJson.get("accessToken").asText();

        mockMvc.perform(post("/api/v1/admin/verifications/" + vrId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "APPROVE",
                                "reason", "Demo verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Internal status endpoint denies missing token, allows core-service token
        mockMvc.perform(get("/internal/users/" + userId + "/status"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/internal/users/" + userId + "/status")
                        .header("X-Internal-Service-Token", "core-internal-test-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerVerification").value("VERIFIED"));

        // Admin suspends user -> existing access token immediately denied!
        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "SUSPENDED",
                                "reason", "Policy violation demo"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        // Forgot password always returns generic 202
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "unknown@example.com"))))
                .andExpect(status().isAccepted());

        assertThat(auditLogRepository.count()).isGreaterThanOrEqualTo(2);
        assertThat(outboxEventRepository.count()).isGreaterThanOrEqualTo(2);
    }
}
