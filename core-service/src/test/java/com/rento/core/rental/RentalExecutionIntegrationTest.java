package com.rento.core.rental;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.core.booking.domain.Booking;
import com.rento.core.booking.domain.BookingStatus;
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
class RentalExecutionIntegrationTest {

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
    static void props(DynamicPropertyRegistry r) throws Exception {
        Path pub = tempDir.resolve("public.pem");
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(KEY_PAIR.getPublic().getEncoded());
        Files.writeString(pub, "-----BEGIN PUBLIC KEY-----\n" + b64 + "\n-----END PUBLIC KEY-----\n");
        r.add("rento.auth.public-key-path", pub::toString);
        r.add("rento.uploads.dir", () -> tempDir.resolve("uploads").toString());
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private BookingRepository bookingRepo;

    @Test
    void t11T12T13HandoverOtpUsageReadingsExtensionAndReturnInspectionWork() throws Exception {
        String admin = token(UUID.randomUUID().toString(), List.of("USER", "ADMIN"));
        String owner = token(UUID.randomUUID().toString(), List.of("USER"));
        String renter = token(UUID.randomUUID().toString(), List.of("USER"));

        String bookingId = createConfirmedBooking(owner, admin, renter);

        // T11: Start handover, issue OTP, try verify before renter ack -> 409
        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("condition", "GOOD"))))
                .andExpect(status().isCreated());

        MvcResult otpRes = mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover/otp")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter))
                .andExpect(status().isOk()).andReturn();
        String otp = objectMapper.readTree(otpRes.getResponse().getContentAsString()).get("otp").asText();

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", otp))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RENTER_ACK_REQUIRED"));

        // Renter acknowledges condition; wrong OTP rejected; valid OTP activates once
        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover/acknowledge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("accept", true))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", "000000".equals(otp) ? "111111" : "000000"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", otp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Double activation rejected
        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/handover/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("otp", otp))))
                .andExpect(status().isConflict());

        // T13: Initial reading 100 accepted; decreasing reading 90 rejected (422)
        MvcResult u1 = mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/usage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "kind", "INITIAL", "unit", "KM", "reading", "100.000"))))
                .andExpect(status().isCreated()).andReturn();
        String u1Id = objectMapper.readTree(u1.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/usage/" + u1Id + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "ACCEPT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("ACCEPTED"));

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/usage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "kind", "FINAL", "unit", "KM", "reading", "90.000"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DECREASING_READING"));

        // T12: Extension requested
        Booking b = bookingRepo.findById(bookingId).orElseThrow();
        Instant newEnd = b.getEndAt().plus(1, ChronoUnit.DAYS);
        mockMvc.perform(post("/api/v1/bookings/" + bookingId + "/extensions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newEnd", newEnd.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.additionalDue").isNotEmpty());

        // Return request -> inspection -> physical return ack
        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/return-request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURN_REQUESTED"));

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/inspection")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conditionReport", Map.of("status", "GOOD"), "damageClaim", "0.00"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/rentals/" + bookingId + "/physical-return/ack")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INSPECTION_PENDING"));
    }

    private String createConfirmedBooking(String owner, String admin, String renter) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/assets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", TOOLS_ID, "title", "Pressure Washer", "description", "2000W washer",
                                "conditionCode", "GOOD", "replacementValue", "15000.00"))))
                .andExpect(status().isCreated()).andReturn();
        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        String id = node.get("id").asText();
        long version = node.get("version").asLong();

        mockMvc.perform(post("/api/v1/assets/" + id + "/pricing")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("model", "DURATION"), Map.entry("durationUnit", "DAY"),
                                Map.entry("unitRate", "400.0000"), Map.entry("minUnits", 1),
                                Map.entry("maxUnits", 30), Map.entry("minCharge", "0.00"),
                                Map.entry("usageUnit", "NONE"), Map.entry("includedQtyPerUnit", "0.000"),
                                Map.entry("usageRate", "0.0000"), Map.entry("discountBps", 0),
                                Map.entry("deposit", "500.00"), Map.entry("graceMinutes", 15),
                                Map.entry("lateHourlyRate", "50.0000")))))
                .andExpect(status().isCreated());

        MvcResult patched = mockMvc.perform(patch("/api/v1/assets/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Pressure Washer", "description", "2000W washer",
                                "conditionCode", "GOOD", "replacementValue", "15000.00", "version", version + 1))))
                .andExpect(status().isOk()).andReturn();
        version = objectMapper.readTree(patched.getResponse().getContentAsString()).get("version").asLong();

        MvcResult sub = mockMvc.perform(post("/api/v1/assets/" + id + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", version))))
                .andExpect(status().isOk()).andReturn();
        version = objectMapper.readTree(sub.getResponse().getContentAsString()).get("version").asLong();

        mockMvc.perform(post("/api/v1/admin/assets/" + id + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "APPROVE", "reason", "OK", "version", version))))
                .andExpect(status().isOk());

        Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        Instant end = start.plus(2, ChronoUnit.DAYS);
        MvcResult q = mockMvc.perform(post("/api/v1/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assetId", id, "startAt", start.toString(), "endAt", end.toString()))))
                .andExpect(status().isCreated()).andReturn();
        String quoteId = objectMapper.readTree(q.getResponse().getContentAsString()).get("quoteId").asText();

        MvcResult br = mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + renter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quoteId", quoteId))))
                .andExpect(status().isCreated()).andReturn();
        String bookingId = objectMapper.readTree(br.getResponse().getContentAsString()).get("id").asText();

        Booking booking = bookingRepo.findById(bookingId).orElseThrow();
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepo.save(booking);
        return bookingId;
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
