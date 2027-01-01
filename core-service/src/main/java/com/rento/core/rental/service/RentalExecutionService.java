package com.rento.core.rental.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.core.api.ApiException;
import com.rento.core.booking.domain.Booking;
import com.rento.core.booking.domain.BookingStatus;
import com.rento.core.booking.domain.BookingStatusHistory;
import com.rento.core.booking.repo.BookingRepository;
import com.rento.core.booking.repo.BookingStatusHistoryRepository;
import com.rento.core.booking.service.PriceCalculator;
import com.rento.core.catalogue.repo.AssetRepository;
import com.rento.core.rental.domain.Handover;
import com.rento.core.rental.domain.HandoverChallenge;
import com.rento.core.rental.domain.RentalExtension;
import com.rento.core.rental.domain.ReturnInspection;
import com.rento.core.rental.domain.UsageRecord;
import com.rento.core.rental.repo.HandoverChallengeRepository;
import com.rento.core.rental.repo.HandoverRepository;
import com.rento.core.rental.repo.RentalExtensionRepository;
import com.rento.core.rental.repo.ReturnInspectionRepository;
import com.rento.core.rental.repo.UsageRecordRepository;
import com.rento.core.security.AuthenticatedUser;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalExecutionService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<BookingStatus> BLOCKING = List.of(
            BookingStatus.REQUESTED, BookingStatus.APPROVED_PENDING_PAYMENT, BookingStatus.CONFIRMED,
            BookingStatus.HANDOVER_PENDING, BookingStatus.ACTIVE, BookingStatus.RETURN_REQUESTED,
            BookingStatus.INSPECTION_PENDING, BookingStatus.DISPUTED, BookingStatus.SETTLEMENT_PENDING);

    private final BookingRepository bookingRepo;
    private final BookingStatusHistoryRepository historyRepo;
    private final AssetRepository assetRepo;
    private final HandoverRepository handoverRepo;
    private final HandoverChallengeRepository challengeRepo;
    private final UsageRecordRepository usageRepo;
    private final RentalExtensionRepository extensionRepo;
    private final ReturnInspectionRepository inspectionRepo;
    private final ObjectMapper objectMapper;
    private final int defaultCommissionBps;

    public RentalExecutionService(
            BookingRepository bookingRepo,
            BookingStatusHistoryRepository historyRepo,
            AssetRepository assetRepo,
            HandoverRepository handoverRepo,
            HandoverChallengeRepository challengeRepo,
            UsageRecordRepository usageRepo,
            RentalExtensionRepository extensionRepo,
            ReturnInspectionRepository inspectionRepo,
            ObjectMapper objectMapper,
            @Value("${rento.commission-bps:1000}") int defaultCommissionBps) {
        this.bookingRepo = bookingRepo;
        this.historyRepo = historyRepo;
        this.assetRepo = assetRepo;
        this.handoverRepo = handoverRepo;
        this.challengeRepo = challengeRepo;
        this.usageRepo = usageRepo;
        this.extensionRepo = extensionRepo;
        this.inspectionRepo = inspectionRepo;
        this.objectMapper = objectMapper;
        this.defaultCommissionBps = defaultCommissionBps;
    }

    @Transactional
    public Map<String, Object> startHandover(
            AuthenticatedUser actor, String bookingId, Map<String, Object> conditionReport, String traceId) {
        Booking booking = findBooking(bookingId);
        if (!booking.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the owner can start handover");
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "Booking must be CONFIRMED before handover");
        }
        Instant now = Instant.now();
        Handover h = handoverRepo.save(new Handover(bookingId, toJson(conditionReport), now));
        booking.setStatus(BookingStatus.HANDOVER_PENDING);
        bookingRepo.save(booking);
        historyRepo.save(new BookingStatusHistory(bookingId, "CONFIRMED", "HANDOVER_PENDING", actor.id(), null, traceId));
        return Map.of("handoverId", h.getId(), "bookingId", bookingId, "status", "HANDOVER_PENDING");
    }

    @Transactional
    public Map<String, Object> acknowledgeHandover(AuthenticatedUser actor, String bookingId, boolean accept) {
        Booking booking = findBooking(bookingId);
        if (!booking.getRenterId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the renter can acknowledge handover");
        }
        Handover h = handoverRepo.findByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "HANDOVER_NOT_FOUND", "Handover not found"));
        h.setRenterAckAt(accept ? Instant.now() : null);
        handoverRepo.save(h);
        return Map.of("accepted", accept, "handoverId", h.getId());
    }

    @Transactional
    public Map<String, Object> issueHandoverOtp(AuthenticatedUser actor, String bookingId) {
        Booking booking = findBooking(bookingId);
        if (!booking.getRenterId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the renter can view handover OTP");
        }
        Handover h = handoverRepo.findByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "HANDOVER_NOT_FOUND", "Handover not found"));
        Instant now = Instant.now();
        challengeRepo.findTopByHandoverIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(h.getId())
                .ifPresent(prev -> { prev.revoke(now); challengeRepo.save(prev); });

        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        String salt = randomHex(16);
        String hash = sha256(salt + ":" + otp);
        Instant expiresAt = now.plus(Duration.ofMinutes(10));
        challengeRepo.save(new HandoverChallenge(h.getId(), hash, salt, expiresAt));
        // Never log OTP!
        return Map.of("otp", otp, "expiresAt", expiresAt.toString());
    }

    // Commit failed attempt increments even when throwing ApiException on wrong OTP
    @Transactional(noRollbackFor = ApiException.class)
    public Map<String, Object> verifyHandoverOtp(
            AuthenticatedUser actor, String bookingId, String otp, String traceId) {
        Booking booking = findBooking(bookingId);
        if (!booking.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the owner can verify handover OTP");
        }
        if (booking.getStatus() != BookingStatus.HANDOVER_PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Booking is not awaiting handover");
        }
        Handover h = handoverRepo.findByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "HANDOVER_NOT_FOUND", "Handover not found"));
        if (h.getRenterAckAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "RENTER_ACK_REQUIRED",
                    "Renter must acknowledge condition report before OTP verification");
        }
        HandoverChallenge ch = challengeRepo
                .findTopByHandoverIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(h.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "OTP_UNAVAILABLE", "No active OTP"));

        Instant now = Instant.now();
        if (ch.getExpiresAt().isBefore(now)) {
            throw new ApiException(HttpStatus.CONFLICT, "OTP_EXPIRED", "OTP has expired");
        }
        if (ch.getAttempts() >= 5) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_MAX_ATTEMPTS", "Maximum OTP attempts exceeded");
        }
        ch.incrementAttempts();
        if (!MessageDigest.isEqual(
                sha256(ch.getSalt() + ":" + otp).getBytes(StandardCharsets.UTF_8),
                ch.getOtpHash().getBytes(StandardCharsets.UTF_8))) {
            challengeRepo.save(ch);
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP");
        }
        ch.markUsed(now);
        challengeRepo.save(ch);
        h.setCompletedAt(now);
        handoverRepo.save(h);
        booking.setStatus(BookingStatus.ACTIVE);
        booking.setActualHandoverAt(now);
        bookingRepo.save(booking);
        historyRepo.save(new BookingStatusHistory(bookingId, "HANDOVER_PENDING", "ACTIVE", actor.id(), null, traceId));
        return Map.of("bookingId", bookingId, "status", "ACTIVE", "actualHandoverAt", now.toString());
    }

    @Transactional
    public Map<String, Object> recordUsage(
            AuthenticatedUser actor, String bookingId, String kind, String unit, BigDecimal reading, Instant observedAt) {
        Booking booking = findBooking(bookingId);
        requireParticipant(actor, booking);
        if (reading == null || reading.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_READING", "Reading must be nonnegative");
        }
        // T13: reject decreasing reading relative to prior recorded reading
        List<UsageRecord> prior = usageRepo.findByBookingIdOrderByObservedAtAsc(bookingId);
        for (UsageRecord r : prior) {
            if (!"REJECTED".equals(r.getState()) && reading.compareTo(r.getReading()) < 0) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "DECREASING_READING",
                        "Reading cannot be less than previous reading (" + r.getReading() + ")");
            }
        }
        UsageRecord saved = usageRepo.save(new UsageRecord(
                bookingId, kind, unit, reading, observedAt == null ? Instant.now() : observedAt, actor.id()));
        return Map.of("id", saved.getId(), "reading", saved.getReading().toPlainString(), "state", saved.getState());
    }

    @Transactional
    public Map<String, Object> decideUsage(
            AuthenticatedUser actor, String bookingId, String recordId, String decision) {
        Booking booking = findBooking(bookingId);
        requireParticipant(actor, booking);
        UsageRecord rec = usageRepo.findByIdAndBookingId(recordId, bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USAGE_NOT_FOUND", "Usage record not found"));
        if (rec.getSubmittedBy().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Cannot accept or reject your own reading");
        }
        rec.setState("ACCEPT".equalsIgnoreCase(decision) ? "ACCEPTED" : "REJECTED");
        rec.setAcceptedBy(actor.id());
        usageRepo.save(rec);
        return Map.of("id", rec.getId(), "state", rec.getState());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> requestExtension(
            AuthenticatedUser actor, String bookingId, Instant newEnd, BigDecimal expectedUsage) {
        Booking booking = findBooking(bookingId);
        if (!booking.getRenterId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the renter can request an extension");
        }
        if (booking.getStatus() != BookingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Only ACTIVE rentals can be extended");
        }
        if (!newEnd.isAfter(booking.getEndAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "newEnd must be after current end");
        }
        assetRepo.findByIdForUpdate(booking.getAssetId()).orElseThrow();

        if (extensionRepo.existsByBookingIdAndStatusIn(bookingId, List.of("REQUESTED", "APPROVED_PENDING_PAYMENT"))) {
            throw new ApiException(HttpStatus.CONFLICT, "EXTENSION_EXISTS", "An open extension already exists");
        }
        boolean conflict = bookingRepo.existsOverlapping(
                booking.getAssetId(), BLOCKING, booking.getEndAt(), newEnd);
        if (conflict) {
            throw new ApiException(HttpStatus.CONFLICT, "ASSET_UNAVAILABLE",
                    "Requested extension interval conflicts with another booking");
        }

        PriceCalculator.RuleSpec rule = readRule(booking.getPricingSnapshot());
        BigDecimal usage = expectedUsage == null ? booking.getExpectedUsage() : expectedUsage;
        PriceCalculator.QuoteBreakdown recalc = PriceCalculator.calculateQuote(
                rule, booking.getStartAt(), newEnd, usage, defaultCommissionBps);
        BigDecimal additionalDue = recalc.rentSubtotal().subtract(booking.getUpfrontRent()).max(BigDecimal.ZERO);

        String status = additionalDue.signum() == 0 ? "CONFIRMED" : "REQUESTED";
        RentalExtension ext = extensionRepo.save(new RentalExtension(
                bookingId, booking.getEndAt(), newEnd, usage, additionalDue,
                booking.getPricingSnapshot(), status,
                "REQUESTED".equals(status) ? Instant.now().plus(Duration.ofHours(2)) : null));
        if ("CONFIRMED".equals(status)) {
            booking.setEndAt(newEnd);
            bookingRepo.save(booking);
        }
        return Map.of("extensionId", ext.getId(), "status", status,
                "additionalDue", additionalDue.toPlainString(), "newEnd", newEnd.toString());
    }

    @Transactional
    public Map<String, Object> requestReturn(AuthenticatedUser actor, String bookingId, String traceId) {
        Booking booking = findBooking(bookingId);
        requireParticipant(actor, booking);
        if (booking.getStatus() != BookingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Only ACTIVE rentals can request return");
        }
        booking.setStatus(BookingStatus.RETURN_REQUESTED);
        bookingRepo.save(booking);
        historyRepo.save(new BookingStatusHistory(bookingId, "ACTIVE", "RETURN_REQUESTED", actor.id(), null, traceId));
        return Map.of("bookingId", bookingId, "status", "RETURN_REQUESTED");
    }

    @Transactional
    public Map<String, Object> recordInspection(
            AuthenticatedUser actor, String bookingId, Map<String, Object> conditionReport,
            BigDecimal damageClaim, String claimReason) {
        Booking booking = findBooking(bookingId);
        if (!booking.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only owner can record return inspection");
        }
        BigDecimal claim = damageClaim == null ? BigDecimal.ZERO : damageClaim;
        Instant now = Instant.now();
        ReturnInspection insp = inspectionRepo.save(new ReturnInspection(
                bookingId, toJson(conditionReport), claim, claimReason,
                "{}", now, now.plus(Duration.ofHours(48))));
        return Map.of("inspectionId", insp.getId(), "claimedDamage", claim.toPlainString());
    }

    @Transactional
    public Map<String, Object> acknowledgePhysicalReturn(AuthenticatedUser actor, String bookingId, String traceId) {
        Booking booking = findBooking(bookingId);
        if (!booking.getRenterId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only renter can acknowledge physical return");
        }
        ReturnInspection insp = inspectionRepo.findByBookingId(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INSPECTION_NOT_FOUND",
                        "Inspection not recorded yet"));
        Instant now = Instant.now();
        insp.setPhysicalAckAt(now);
        inspectionRepo.save(insp);
        booking.setActualReturnAt(now);
        booking.setStatus(BookingStatus.INSPECTION_PENDING);
        bookingRepo.save(booking);
        historyRepo.save(new BookingStatusHistory(bookingId, "RETURN_REQUESTED", "INSPECTION_PENDING", actor.id(), null, traceId));
        return Map.of("bookingId", bookingId, "status", "INSPECTION_PENDING", "actualReturnAt", now.toString());
    }

    private Booking findBooking(String id) {
        return bookingRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking not found"));
    }

    private void requireParticipant(AuthenticatedUser actor, Booking booking) {
        if (!booking.getRenterId().equals(actor.id()) && !booking.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Not a booking participant");
        }
    }

    private PriceCalculator.RuleSpec readRule(String json) {
        try {
            return objectMapper.readValue(json, PriceCalculator.RuleSpec.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to read pricing snapshot", ex);
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj == null ? Map.of() : obj);
        } catch (Exception ex) {
            throw new IllegalStateException("JSON serialization failed", ex);
        }
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    private static String sha256(String data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
