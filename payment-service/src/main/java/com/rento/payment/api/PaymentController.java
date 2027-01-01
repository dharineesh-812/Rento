package com.rento.payment.api;

import com.rento.payment.security.AuthenticatedUser;
import com.rento.payment.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/orders")
    public ResponseEntity<PaymentService.OrderResponse> createOrder(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PaymentService.CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.createOrder(actor, request, idempotencyKey));
    }

    @GetMapping("/orders/{id}")
    public PaymentService.OrderResponse getOrder(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id) {
        return paymentService.getOrder(actor, id);
    }

    @PostMapping("/orders/{id}/mock-result")
    public PaymentService.OrderResponse mockResult(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody PaymentService.MockResultRequest request,
            HttpServletRequest servletRequest) {
        return paymentService.simulateMockResult(
                actor, id, request.result(), GlobalExceptionHandler.traceId(servletRequest));
    }

    @PostMapping("/webhooks/{provider}")
    public Map<String, Object> webhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestBody String rawBody,
            HttpServletRequest servletRequest) {
        return paymentService.handleWebhook(
                provider, rawBody, signature, GlobalExceptionHandler.traceId(servletRequest));
    }

    @GetMapping("/history")
    public List<PaymentService.OrderResponse> history(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return paymentService.history(actor, page, size);
    }
}
