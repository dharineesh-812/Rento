package com.rento.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.user.User;
import com.rento.user.UserRepository;
import com.rento.user.UserRole;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
        "rento.jwt.secret=integration-test-secret-key-at-least-32-bytes",
        "rento.rate-limit.login-max-attempts=3",
        "rento.rate-limit.login-window-seconds=60",
        "rento.admin-seed.name=Rento Admin",
        "rento.admin-seed.email=admin@rento.test",
        "rento.admin-seed.password=AdminPass123"
})
class AuthIntegrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("rento")
            .withUsername("rento")
            .withPassword("rento_test");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanNonAdminUsers() {
        userRepository.findAll().stream()
                .filter(user -> !"admin@rento.test".equalsIgnoreCase(user.getEmail()))
                .forEach(userRepository::delete);
    }

    @Test
    void adminIsSeededFromEnvironmentVariables() {
        User admin = userRepository.findByEmailIgnoreCase("admin@rento.test").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.getPasswordHash()).isNotEqualTo("AdminPass123");
    }

    @Test
    void registerLoginMeAndLogoutFlowUsesHttpOnlyJwtCookie() throws Exception {
        String registerBody = objectMapper.writeValueAsString(Map.of(
                "name", "Asha Tenant",
                "email", "asha@example.com",
                "password", "StrongPass1",
                "role", "TENANT"
        ));

        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.role").value("TENANT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        Cookie authCookie = registerResult.getResponse().getCookie("rento_auth");
        assertThat(authCookie).isNotNull();
        assertThat(authCookie.isHttpOnly()).isTrue();

        mockMvc.perform(get("/api/v1/auth/me").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha@example.com"));

        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout").with(csrf()))
                .andExpect(status().isNoContent())
                .andReturn();

        Cookie cleared = logoutResult.getResponse().getCookie("rento_auth");
        assertThat(cleared).isNotNull();
        assertThat(cleared.getMaxAge()).isZero();
    }

    @Test
    void duplicateEmailAndWeakPasswordAndAdminRoleRegistrationAreRejected() throws Exception {
        String validBody = objectMapper.writeValueAsString(Map.of(
                "name", "Ravi Owner",
                "email", "ravi@example.com",
                "password", "StrongPass1",
                "role", "OWNER"
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));

        String weakPasswordBody = objectMapper.writeValueAsString(Map.of(
                "name", "Weak User",
                "email", "weak@example.com",
                "password", "weak",
                "role", "TENANT"
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(weakPasswordBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());

        String adminRoleBody = objectMapper.writeValueAsString(Map.of(
                "name", "Sneaky Admin",
                "email", "sneaky@example.com",
                "password", "StrongPass1",
                "role", "ADMIN"
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminRoleBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ROLE"));
    }

    @Test
    void unauthenticatedAndForbiddenAndMissingCsrfAreEnforced() throws Exception {
        // 401 when unauthenticated
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // 403 when CSRF token is missing on POST
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // 403 when TENANT accesses ADMIN route
        String tenantBody = objectMapper.writeValueAsString(Map.of(
                "name", "Maya Tenant",
                "email", "maya@example.com",
                "password", "StrongPass1",
                "role", "TENANT"
        ));
        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tenantBody))
                .andExpect(status().isCreated())
                .andReturn();
        Cookie tenantCookie = registerResult.getResponse().getCookie("rento_auth");

        mockMvc.perform(get("/api/v1/admin/users").cookie(tenantCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void loginRateLimitReturns429AfterConfiguredAttempts() throws Exception {
        String wrongLogin = objectMapper.writeValueAsString(Map.of(
                "email", "ratelimit@example.com",
                "password", "WrongPass1"
        ));

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(wrongLogin))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongLogin))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }
}
