package com.rento.core.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.core.booking.repo.BookingRepository;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
class BookingIntegrationTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final String TOOLS_ID = "10000000-0000-0000-0000-000000000002";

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

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void t06ConcurrentBookingsExactlyOneWinsAndAdjacencySucceeds() throws Exception {
        String admin = token(UUID.randomUUID().toString(), List.of("USER", "ADMIN"));
        String owner = token(UUID.randomUUID().toString(), List.of("USER"));
        String renter1 = token(UUID.randomUUID().toString(), List.of("USER"));
        String renter2 = token(UUID.randomUUID().toString(), List.of("USER"));

        String assetId = createPublishWithPricing(owner, admin);
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        Instant end = start.plus(2, ChronoUnit.DAYS);

        String q1 = createQuote(renter1, assetId, start, end);
        String q2 = createQuote(renter2, assetId, start, end);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService exec = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> f1 = exec.submit(() -> bookAtLatch(renter1, q1, ready, go));
            Future<Integer> f2 = exec.submit(() -> bookAtLatch(renter2, q2, ready, go));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<Integer> statuses = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            exec.shutdownNow();
        }

        // Adjacent half-open booking [end, end + 1 day) must succeed!
        String qAdj = createQuote(renter1, assetId, end, end.plus(1, ChronoUnit.DAYS));
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quoteId", qAdj))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"));
    }

    @Test
    void t07OwnAssetRejectedSingleUseQuoteAndOwnerApprovalFlow() throws Exception {
        String admin = token(UUID.randomUUID().toString(), List.of("USER", "ADMIN"));
        String owner = token(UUID.randomUUID().toString(), List.of("USER"));
        String renter = token(UUID.randomUUID().toString(), List.of("USER"));

        String assetId = createPublishWithPricing(owner, admin);
        Instant start = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        Instant end = start.plus(1, ChronoUnit.DAYS);

        // Cannot quote own asset
        mockMvc.perform(post("/api/v1/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assetId", assetId, "startAt", start.toString(), "endAt", end.toString()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CANNOT_BOOK_OWN_ASSET"));

        String quoteId = createQuote(renter, assetId, start, end);
        MvcResult bookRes = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quoteId", quoteId))))
                .andExpect(status().isCreated())
                .andReturn();
        String bookingId = objectMapper.readTree(bookRes.getResponse().getContentAsString()).get("id").asText();

        // Single-use quote rejected on second attempt
        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quoteId", quoteId))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUOTE_ALREADY_USED"));

        // Owner approves -> APPROVED_PENDING_PAYMENT
        mockMvc.perform(post("/api/v1/bookings/" + bookingId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED_PENDING_PAYMENT"))
                .andExpect(jsonPath("$.holdUntil").isNotEmpty());
    }

    private int bookAtLatch(String token, String quoteId, CountDownLatch ready, CountDownLatch go) throws Exception {
        ready.countDown();
        go.await(5, TimeUnit.SECONDS);
        return mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quoteId", quoteId))))
                .andReturn().getResponse().getStatus();
    }

    private String createQuote(String renter, String assetId, Instant start, Instant end) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assetId", assetId, "startAt", start.toString(), "endAt", end.toString()))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("quoteId").asText();
    }

    private String createPublishWithPricing(String owner, String admin) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/assets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", TOOLS_ID,
                                "title", "Makita Drill",
                                "description", "Cordless hammer drill",
                                "conditionCode", "GOOD",
                                "replacementValue", "12000.00"))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        String id = node.get("id").asText();
        long version = node.get("version").asLong();

        mockMvc.perform(post("/api/v1/assets/" + id + "/pricing")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("model", "DURATION"),
                                Map.entry("durationUnit", "DAY"),
                                Map.entry("unitRate", "300.0000"),
                                Map.entry("minUnits", 1),
                                Map.entry("maxUnits", 30),
                                Map.entry("minCharge", "0.00"),
                                Map.entry("usageUnit", "NONE"),
                                Map.entry("includedQtyPerUnit", "0.000"),
                                Map.entry("usageRate", "0.0000"),
                                Map.entry("discountBps", 0),
                                Map.entry("deposit", "500.00"),
                                Map.entry("graceMinutes", 15),
                                Map.entry("lateHourlyRate", "50.0000")))))
                .andExpect(status().isCreated());

        // Reload asset version after pricing updated currentPricingRuleId
        MvcResult patched = mockMvc.perform(patch("/api/v1/assets/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Makita Drill",
                                "description", "Cordless hammer drill",
                                "conditionCode", "GOOD",
                                "replacementValue", "12000.00",
                                "version", version + 1))))
                .andExpect(status().isOk())
                .andReturn();
        version = objectMapper.readTree(patched.getResponse().getContentAsString()).get("version").asLong();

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
