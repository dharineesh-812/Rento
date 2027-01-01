package com.rento.core.rental.api;

import com.rento.core.api.GlobalExceptionHandler;
import com.rento.core.rental.service.RentalExecutionService;
import com.rento.core.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RentalExecutionController {

    private final RentalExecutionService service;

    public RentalExecutionController(RentalExecutionService service) {
        this.service = service;
    }

    public record HandoverAckRequest(boolean accept) {}
    public record VerifyOtpRequest(String otp) {}
    public record UsageRequest(String kind, String unit, BigDecimal reading, Instant observedAt) {}
    public record UsageDecisionRequest(String decision) {}
    public record ExtensionRequest(Instant newEnd, BigDecimal expectedUsage) {}
    public record InspectionRequest(Map<String, Object> conditionReport, BigDecimal damageClaim, String claimReason) {}

    @PostMapping("/rentals/{bookingId}/handover")
    public ResponseEntity<Map<String, Object>> startHandover(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.startHandover(actor, bookingId, body, GlobalExceptionHandler.traceId(req)));
    }

    @PostMapping("/rentals/{bookingId}/handover/acknowledge")
    public Map<String, Object> ackHandover(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @RequestBody HandoverAckRequest body) {
        return service.acknowledgeHandover(actor, bookingId, body.accept());
    }

    @PostMapping("/rentals/{bookingId}/handover/otp")
    public Map<String, Object> issueOtp(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId) {
        return service.issueHandoverOtp(actor, bookingId);
    }

    @PostMapping("/rentals/{bookingId}/handover/verify")
    public Map<String, Object> verifyOtp(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @RequestBody VerifyOtpRequest body,
            HttpServletRequest req) {
        return service.verifyHandoverOtp(actor, bookingId, body.otp(), GlobalExceptionHandler.traceId(req));
    }

    @PostMapping("/rentals/{bookingId}/usage")
    public ResponseEntity<Map<String, Object>> recordUsage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @RequestBody UsageRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.recordUsage(
                actor, bookingId, body.kind(), body.unit(), body.reading(), body.observedAt()));
    }

    @PostMapping("/rentals/{bookingId}/usage/{recordId}/decision")
    public Map<String, Object> decideUsage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @PathVariable String recordId,
            @RequestBody UsageDecisionRequest body) {
        return service.decideUsage(actor, bookingId, recordId, body.decision());
    }

    @PostMapping("/bookings/{bookingId}/extensions")
    public ResponseEntity<Map<String, Object>> requestExtension(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @RequestBody ExtensionRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.requestExtension(actor, bookingId, body.newEnd(), body.expectedUsage()));
    }

    @PostMapping("/rentals/{bookingId}/return-request")
    public Map<String, Object> requestReturn(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            HttpServletRequest req) {
        return service.requestReturn(actor, bookingId, GlobalExceptionHandler.traceId(req));
    }

    @PostMapping("/rentals/{bookingId}/inspection")
    public ResponseEntity<Map<String, Object>> recordInspection(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            @RequestBody InspectionRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.recordInspection(
                actor, bookingId, body.conditionReport(), body.damageClaim(), body.claimReason()));
    }

    @PostMapping("/rentals/{bookingId}/physical-return/ack")
    public Map<String, Object> ackPhysicalReturn(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String bookingId,
            HttpServletRequest req) {
        return service.acknowledgePhysicalReturn(actor, bookingId, GlobalExceptionHandler.traceId(req));
    }
}
