package com.rento.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.payment.domain.LedgerEntry;
import com.rento.payment.repo.LedgerEntryRepository;
import com.rento.payment.repo.OutboxEventRepository;
import com.rento.payment.repo.PaymentTransactionRepository;
import com.rento.payment.service.PaymentService;
import io.jsonwebtoken.Jwts;
import java.math.BigDecimal;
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
import org.flywaydb.core.Flyway;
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
class PaymentIntegrationTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final String SECRET = "test-webhook-secret-123";

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("rento_payment")
            .withUsername("rento_payment_user")
            .withPassword("rento_payment_test");

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) throws Exception {
        Path pub = tempDir.resolve("public.pem");
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(KEY_PAIR.getPublic().getEncoded());
        Files.writeString(pub, "-----BEGIN PUBLIC KEY-----\n" + b64 + "\n-----END PUBLIC KEY-----\n");
        r.add("rento.auth.public-key-path", pub::toString);
        r.add("rento.payment.webhook-secret", () -> SECRET);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Flyway flyway;
    @Autowired private LedgerEntryRepository ledgerEntryRepo;
    @Autowired private PaymentTransactionRepository txRepo;
    @Autowired private OutboxEventRepository outboxRepo;

    @Test
    void t09AndT10IdempotencyWebhookSignatureMismatchAndBalancedLedger() throws Exception {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("2");

        String payer = token(UUID.randomUUID().toString(), List.of("USER"));
        String bookingId = UUID.randomUUID().toString();
        String instId = UUID.randomUUID().toString();
        String body = objectMapper.writeValueAsString(Map.of(
                "bookingId", bookingId, "purpose", "INITIAL", "instructionId", instId, "amount", "2000.00"));

        // T10: Idempotent create order
        MvcResult r1 = mockMvc.perform(post("/api/v1/payments/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + payer)
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        JsonNode o1 = objectMapper.readTree(r1.getResponse().getContentAsString());
        String orderId = o1.get("id").asText();
        String providerOrderId = o1.get("providerOrderId").asText();

        // Repeat same key + same body -> same order
        MvcResult r2 = mockMvc.perform(post("/api/v1/payments/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + payer)
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        assertThat(objectMapper.readTree(r2.getResponse().getContentAsString()).get("id").asText()).isEqualTo(orderId);

        // Same key + altered body -> 409
        String altered = objectMapper.writeValueAsString(Map.of(
                "bookingId", bookingId, "purpose", "INITIAL", "instructionId", instId, "amount", "9999.00"));
        mockMvc.perform(post("/api/v1/payments/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + payer)
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(altered))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        // T09: Invalid webhook signature -> 401
        String badPayload = objectMapper.writeValueAsString(Map.of(
                "eventId", "evt-bad", "providerOrderId", providerOrderId,
                "providerPaymentId", "pay-bad", "amount", "2000.00", "currency", "INR", "status", "CAPTURED"));
        mockMvc.perform(post("/api/v1/payments/webhooks/mock")
                        .header("X-Webhook-Signature", "wrong-signature")
                        .contentType(MediaType.APPLICATION_JSON).content(badPayload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));

        // T09: Mismatched amount -> quarantined, order remains PENDING
        String mismatch = objectMapper.writeValueAsString(Map.of(
                "eventId", "evt-mismatch", "providerOrderId", providerOrderId,
                "providerPaymentId", "pay-mismatch", "amount", "100.00", "currency", "INR", "status", "CAPTURED"));
        mockMvc.perform(post("/api/v1/payments/webhooks/mock")
                        .header("X-Webhook-Signature", PaymentService.hmacSha256(mismatch, SECRET))
                        .contentType(MediaType.APPLICATION_JSON).content(mismatch))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUARANTINED"));

        // Valid capture succeeds once + duplicate event ignored
        String good = objectMapper.writeValueAsString(Map.of(
                "eventId", "evt-good-1", "providerOrderId", providerOrderId,
                "providerPaymentId", "pay-good-1", "amount", "2000.00", "currency", "INR", "status", "CAPTURED"));
        String goodSig = PaymentService.hmacSha256(good, SECRET);
        mockMvc.perform(post("/api/v1/payments/webhooks/mock")
                        .header("X-Webhook-Signature", goodSig)
                        .contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("SUCCEEDED"));

        mockMvc.perform(post("/api/v1/payments/webhooks/mock")
                        .header("X-Webhook-Signature", goodSig)
                        .contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE_IGNORED"));

        // Balanced double-entry ledger invariant: sum(DEBIT) == sum(CREDIT) == 2000.00
        List<LedgerEntry> entries = ledgerEntryRepo.findAll();
        BigDecimal debit = entries.stream().filter(e -> "DEBIT".equals(e.getDirection()))
                .map(LedgerEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = entries.stream().filter(e -> "CREDIT".equals(e.getDirection()))
                .map(LedgerEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(debit).isEqualByComparingTo("2000.00");
        assertThat(credit).isEqualByComparingTo("2000.00");
        assertThat(txRepo.count()).isEqualTo(1);
        assertThat(outboxRepo.count()).isEqualTo(1);
    }

    private String token(String userId, List<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder().id(UUID.randomUUID().toString()).subject(userId)
                .issuer("rento-auth").audience().add("rento-api").and().claim("roles", roles)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(600)))
                .signWith(KEY_PAIR.getPrivate(), Jwts.SIG.RS256).compact();
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return g.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
