package com.rento.payment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.payment.api.ApiException;
import com.rento.payment.domain.IdempotencyKey;
import com.rento.payment.domain.LedgerBatch;
import com.rento.payment.domain.LedgerEntry;
import com.rento.payment.domain.OutboxEvent;
import com.rento.payment.domain.PaymentOrder;
import com.rento.payment.domain.PaymentTransaction;
import com.rento.payment.domain.WebhookEvent;
import com.rento.payment.repo.IdempotencyKeyRepository;
import com.rento.payment.repo.LedgerBatchRepository;
import com.rento.payment.repo.LedgerEntryRepository;
import com.rento.payment.repo.OutboxEventRepository;
import com.rento.payment.repo.PaymentOrderRepository;
import com.rento.payment.repo.PaymentTransactionRepository;
import com.rento.payment.repo.WebhookEventRepository;
import com.rento.payment.security.AuthenticatedUser;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentOrderRepository orderRepo;
    private final PaymentTransactionRepository txRepo;
    private final WebhookEventRepository webhookRepo;
    private final LedgerBatchRepository batchRepo;
    private final LedgerEntryRepository entryRepo;
    private final IdempotencyKeyRepository idempotencyRepo;
    private final OutboxEventRepository outboxRepo;
    private final ObjectMapper objectMapper;
    private final String provider;
    private final String webhookSecret;
    private final boolean mockEnabled;

    public record CreateOrderRequest(
            @NotBlank String bookingId,
            @NotBlank String purpose,
            @NotBlank String instructionId,
            @NotNull @DecimalMin("0.01") BigDecimal amount
    ) {
    }

    public record OrderResponse(
            String id, String bookingId, String payerId, String instructionId, String purpose,
            String amount, String currency, String provider, String providerOrderId,
            String status, String refundState, Instant expiresAt
    ) {
    }

    public record MockResultRequest(@NotBlank String result) {
    }

    public PaymentService(
            PaymentOrderRepository orderRepo,
            PaymentTransactionRepository txRepo,
            WebhookEventRepository webhookRepo,
            LedgerBatchRepository batchRepo,
            LedgerEntryRepository entryRepo,
            IdempotencyKeyRepository idempotencyRepo,
            OutboxEventRepository outboxRepo,
            ObjectMapper objectMapper,
            @Value("${rento.payment.provider:mock}") String provider,
            @Value("${rento.payment.webhook-secret:mock-webhook-secret-change-in-prod}") String webhookSecret,
            @Value("${rento.payment.mock-enabled:true}") boolean mockEnabled) {
        this.orderRepo = orderRepo;
        this.txRepo = txRepo;
        this.webhookRepo = webhookRepo;
        this.batchRepo = batchRepo;
        this.entryRepo = entryRepo;
        this.idempotencyRepo = idempotencyRepo;
        this.outboxRepo = outboxRepo;
        this.objectMapper = objectMapper;
        this.provider = provider;
        this.webhookSecret = webhookSecret;
        this.mockEnabled = mockEnabled;
    }

    @Transactional
    public OrderResponse createOrder(AuthenticatedUser actor, CreateOrderRequest req, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED",
                    "Idempotency-Key header is required");
        }
        String reqJson = toJson(req);
        String reqHash = sha256(reqJson);

        Optional<IdempotencyKey> existingKey = idempotencyRepo
                .findByActorIdAndOperationAndRequestKey(actor.id(), "CREATE_ORDER", idempotencyKey);
        if (existingKey.isPresent()) {
            IdempotencyKey idem = existingKey.get();
            if (!idem.getRequestHash().equals(reqHash)) {
                throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                        "Idempotency-Key was already used with a different request body");
            }
            return fromJson(idem.getResponseBody(), OrderResponse.class);
        }

        Optional<PaymentOrder> existingOrder = orderRepo.findByPurposeAndInstructionId(
                req.purpose(), req.instructionId());
        if (existingOrder.isPresent()) {
            return toResponse(existingOrder.get());
        }

        String providerOrderId = "mock_ord_" + UUID.randomUUID().toString().replace("-", "");
        PaymentOrder saved = orderRepo.save(new PaymentOrder(
                req.bookingId(), actor.id(), req.instructionId(), req.purpose(),
                req.amount(), provider, providerOrderId, Instant.now().plus(Duration.ofMinutes(15)), reqHash));

        OrderResponse resp = toResponse(saved);
        idempotencyRepo.save(new IdempotencyKey(
                actor.id(), "CREATE_ORDER", idempotencyKey, reqHash,
                201, toJson(resp), Instant.now().plus(Duration.ofDays(7))));
        return resp;
    }

    @Transactional
    public OrderResponse getOrder(AuthenticatedUser actor, String orderId) {
        PaymentOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Payment order not found"));
        if (!order.getPayerId().equals(actor.id()) && !actor.hasRole("ADMIN")) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Payment order not found");
        }
        return toResponse(order);
    }

    @Transactional
    public OrderResponse simulateMockResult(
            AuthenticatedUser actor, String orderId, String result, String traceId) {
        if (!mockEnabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MOCK_DISABLED", "Mock payments are disabled");
        }
        PaymentOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Payment order not found"));
        if (!order.getPayerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the payer can simulate mock payment");
        }
        String eventId = "evt_" + orderId + "_" + result;
        String paymentId = "mock_pay_" + UUID.randomUUID().toString().replace("-", "");
        String rawPayload = toJson(Map.of(
                "eventId", eventId,
                "providerOrderId", order.getProviderOrderId(),
                "providerPaymentId", paymentId,
                "amount", order.getAmount().toPlainString(),
                "currency", order.getCurrency(),
                "status", "SUCCESS".equalsIgnoreCase(result) ? "CAPTURED" : "FAILED"));
        String sig = hmacSha256(rawPayload, webhookSecret);
        handleWebhook(provider, rawPayload, sig, traceId);
        return toResponse(orderRepo.findById(orderId).orElseThrow());
    }

    @Transactional
    public Map<String, Object> handleWebhook(
            String providerName, String rawBody, String signature, String traceId) {
        if (signature == null || !constantTimeEquals(hmacSha256(rawBody, webhookSecret), signature)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", "Webhook signature verification failed");
        }

        JsonNode payload = parseJson(rawBody);
        String externalEventId = payload.path("eventId").asText("");
        if (externalEventId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EVENT", "eventId is required");
        }

        // Durable inbox deduplication (T10)
        Optional<WebhookEvent> duplicate = webhookRepo.findByProviderAndExternalEventId(providerName, externalEventId);
        if (duplicate.isPresent()) {
            return Map.of("status", "DUPLICATE_IGNORED", "eventId", externalEventId);
        }

        WebhookEvent event = webhookRepo.save(
                new WebhookEvent(providerName, externalEventId, sha256(rawBody), rawBody));

        String providerOrderId = payload.path("providerOrderId").asText("");
        String providerPaymentId = payload.path("providerPaymentId").asText("");
        String amountStr = payload.path("amount").asText("0");
        String currency = payload.path("currency").asText("");
        String captureStatus = payload.path("status").asText("");

        PaymentOrder order = orderRepo.findByProviderAndProviderOrderId(providerName, providerOrderId).orElse(null);
        if (order == null) {
            event.markQuarantined("ORDER_NOT_FOUND");
            webhookRepo.save(event);
            return Map.of("status", "QUARANTINED", "reason", "ORDER_NOT_FOUND");
        }

        BigDecimal capturedAmount = new BigDecimal(amountStr);
        if (order.getAmount().compareTo(capturedAmount) != 0 || !order.getCurrency().equalsIgnoreCase(currency)) {
            event.markQuarantined("AMOUNT_OR_CURRENCY_MISMATCH");
            webhookRepo.save(event);
            return Map.of("status", "QUARANTINED", "reason", "AMOUNT_OR_CURRENCY_MISMATCH");
        }

        if ("FAILED".equalsIgnoreCase(captureStatus)) {
            if ("PENDING".equals(order.getStatus())) {
                order.setStatus("FAILED");
                orderRepo.save(order);
            }
            txRepo.save(new PaymentTransaction(order.getId(), providerPaymentId, capturedAmount, "FAILED", null, "MOCK_FAIL"));
            event.markProcessed();
            webhookRepo.save(event);
            return Map.of("status", "PROCESSED", "orderStatus", order.getStatus());
        }

        if ("SUCCEEDED".equals(order.getStatus()) || txRepo.existsByOrderIdAndStatus(order.getId(), "CAPTURED")) {
            event.markProcessed();
            webhookRepo.save(event);
            return Map.of("status", "ALREADY_CAPTURED", "orderId", order.getId());
        }

        Instant now = Instant.now();
        order.setStatus("SUCCEEDED");
        orderRepo.save(order);

        PaymentTransaction tx = txRepo.save(new PaymentTransaction(
                order.getId(), providerPaymentId, capturedAmount, "CAPTURED", now, null));

        // Double-entry demo ledger: Dr SIMULATED_CLEARING / Cr CUSTOMER_FUNDS_LIABILITY (balanced!)
        String businessRef = "CAPTURE:" + tx.getId();
        if (!batchRepo.existsByBusinessRef(businessRef)) {
            LedgerBatch batch = batchRepo.save(new LedgerBatch(order.getBookingId(), businessRef, "CAPTURE"));
            entryRepo.save(new LedgerEntry(batch.getId(), "SIMULATED_CLEARING", "DEBIT", capturedAmount, null));
            entryRepo.save(new LedgerEntry(batch.getId(), "CUSTOMER_FUNDS_LIABILITY", "CREDIT", capturedAmount, null));
        }

        outboxRepo.save(new OutboxEvent("PaymentVerified", order.getBookingId(), traceId, toJson(Map.of(
                "orderId", order.getId(),
                "transactionId", tx.getId(),
                "bookingId", order.getBookingId(),
                "purpose", order.getPurpose(),
                "instructionId", order.getInstructionId(),
                "amount", capturedAmount.toPlainString(),
                "currency", order.getCurrency(),
                "verifiedAt", now.toString()))));

        event.markProcessed();
        webhookRepo.save(event);
        return Map.of("status", "PROCESSED", "orderStatus", "SUCCEEDED");
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> history(AuthenticatedUser actor, int page, int size) {
        int bounded = Math.min(Math.max(size, 1), 100);
        Page<PaymentOrder> p = orderRepo.findByPayerIdOrderByCreatedAtDesc(actor.id(), PageRequest.of(Math.max(page, 0), bounded));
        return p.getContent().stream().map(this::toResponse).toList();
    }

    private OrderResponse toResponse(PaymentOrder o) {
        return new OrderResponse(o.getId(), o.getBookingId(), o.getPayerId(), o.getInstructionId(),
                o.getPurpose(), o.getAmount().toPlainString(), o.getCurrency(), o.getProvider(),
                o.getProviderOrderId(), o.getStatus(), o.getRefundState(), o.getExpiresAt());
    }

    public static String hmacSha256(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC calculation failed", ex);
        }
    }

    private static String sha256(String data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw new IllegalStateException("JSON serialization failed", ex);
        }
    }

    private <T> T fromJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception ex) {
            throw new IllegalStateException("JSON deserialization failed", ex);
        }
    }

    private JsonNode parseJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_JSON", "Invalid webhook JSON");
        }
    }
}
