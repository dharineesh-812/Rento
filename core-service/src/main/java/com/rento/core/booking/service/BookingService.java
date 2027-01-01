package com.rento.core.booking.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.core.api.ApiException;
import com.rento.core.api.PageResponse;
import com.rento.core.booking.api.BookingDtos;
import com.rento.core.booking.domain.AssetPricingRule;
import com.rento.core.booking.domain.Booking;
import com.rento.core.booking.domain.BookingStatus;
import com.rento.core.booking.domain.BookingStatusHistory;
import com.rento.core.booking.domain.PriceQuote;
import com.rento.core.booking.repo.AssetPricingRuleRepository;
import com.rento.core.booking.repo.BookingRepository;
import com.rento.core.booking.repo.BookingStatusHistoryRepository;
import com.rento.core.booking.repo.PriceQuoteRepository;
import com.rento.core.catalogue.domain.Asset;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.catalogue.repo.AssetRepository;
import com.rento.core.search.repo.AvailabilityBlockRepository;
import com.rento.core.security.AuthenticatedUser;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private static final List<BookingStatus> BLOCKING_STATUSES = List.of(
            BookingStatus.REQUESTED,
            BookingStatus.APPROVED_PENDING_PAYMENT,
            BookingStatus.CONFIRMED,
            BookingStatus.HANDOVER_PENDING,
            BookingStatus.ACTIVE,
            BookingStatus.RETURN_REQUESTED,
            BookingStatus.INSPECTION_PENDING,
            BookingStatus.DISPUTED,
            BookingStatus.SETTLEMENT_PENDING);

    private final AssetRepository assetRepository;
    private final AssetPricingRuleRepository ruleRepository;
    private final PriceQuoteRepository quoteRepository;
    private final BookingRepository bookingRepository;
    private final BookingStatusHistoryRepository historyRepository;
    private final AvailabilityBlockRepository blockRepository;
    private final ObjectMapper objectMapper;
    private final int defaultCommissionBps;

    public BookingService(
            AssetRepository assetRepository,
            AssetPricingRuleRepository ruleRepository,
            PriceQuoteRepository quoteRepository,
            BookingRepository bookingRepository,
            BookingStatusHistoryRepository historyRepository,
            AvailabilityBlockRepository blockRepository,
            ObjectMapper objectMapper,
            @Value("${rento.commission-bps:1000}") int defaultCommissionBps) {
        this.assetRepository = assetRepository;
        this.ruleRepository = ruleRepository;
        this.quoteRepository = quoteRepository;
        this.bookingRepository = bookingRepository;
        this.historyRepository = historyRepository;
        this.blockRepository = blockRepository;
        this.objectMapper = objectMapper;
        this.defaultCommissionBps = defaultCommissionBps;
    }

    @Transactional
    public BookingDtos.PricingRuleResponse createPricingRule(
            AuthenticatedUser actor, String assetId, BookingDtos.CreatePricingRuleRequest req) {
        Asset asset = assetRepository.findByIdForUpdate(assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found"));
        if (!asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not own this asset");
        }
        int nextVersion = ruleRepository.findTopByAssetIdOrderByRuleVersionDesc(assetId)
                .map(r -> r.getRuleVersion() + 1).orElse(1);
        AssetPricingRule saved = ruleRepository.save(new AssetPricingRule(
                assetId, nextVersion, req.model(), req.durationUnit(), req.unitRate(),
                req.minUnits(), req.maxUnits(), req.minCharge(), req.usageUnit(),
                req.includedQtyPerUnit(), req.usageRate(), req.discountThreshold(),
                req.discountBps(), req.deposit(), req.graceMinutes(), req.lateHourlyRate(), req.eventMaxHours()));
        asset.setCurrentPricingRuleId(saved.getId());
        assetRepository.save(asset);
        return new BookingDtos.PricingRuleResponse(
                saved.getId(), saved.getAssetId(), saved.getRuleVersion(),
                saved.getModel(), saved.getDurationUnit(),
                saved.getUnitRate().toPlainString(), saved.getDeposit().toPlainString());
    }

    @Transactional
    public BookingDtos.QuoteResponse createQuote(AuthenticatedUser actor, BookingDtos.CreateQuoteRequest req) {
        Asset asset = assetRepository.findById(req.assetId())
                .filter(a -> a.getStatus() == AssetStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Published asset not found"));
        if (asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "CANNOT_BOOK_OWN_ASSET",
                    "You cannot quote or book your own asset");
        }
        if (asset.getCurrentPricingRuleId() == null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NO_PRICING_RULE",
                    "Asset does not have an active pricing rule");
        }
        AssetPricingRule rule = ruleRepository.findById(asset.getCurrentPricingRuleId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NO_PRICING_RULE",
                        "Asset pricing rule not found"));

        Instant now = Instant.now();
        if (req.startAt().isBefore(now.plus(Duration.ofMinutes(15)))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "START_TOO_SOON",
                    "Booking must start at least 15 minutes from now");
        }

        BigDecimal expectedUsage = req.expectedUsage() == null ? BigDecimal.ZERO : req.expectedUsage();
        PriceCalculator.QuoteBreakdown breakdown = PriceCalculator.calculateQuote(
                rule.toSpec(), req.startAt(), req.endAt(), expectedUsage, defaultCommissionBps);
        Instant expiresAt = now.plus(Duration.ofMinutes(10));

        PriceQuote quote = quoteRepository.save(new PriceQuote(
                asset.getId(), actor.id(), rule.getId(), req.startAt(), req.endAt(),
                expectedUsage, toJson(rule.toSpec()), toJson(breakdown), breakdown.totalDue(), expiresAt));

        return new BookingDtos.QuoteResponse(
                quote.getId(), asset.getId(), quote.getStartAt(), quote.getEndAt(), rule.getRuleVersion(),
                expiresAt, "INR", breakdown.units(), breakdown.base().toPlainString(),
                breakdown.discount().toPlainString(), breakdown.usageCharge().toPlainString(),
                breakdown.minimumAdjustment().toPlainString(), breakdown.rentSubtotal().toPlainString(),
                breakdown.deposit().toPlainString(), breakdown.totalDue().toPlainString(), defaultCommissionBps);
    }

    // Lock asset row first under READ_COMMITTED so concurrent requests see committed reservations (T06).
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingDtos.BookingResponse createBooking(
            AuthenticatedUser actor, BookingDtos.CreateBookingRequest req, String traceId) {
        PriceQuote quote = quoteRepository.findById(req.quoteId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUOTE_NOT_FOUND", "Quote not found"));
        if (!quote.getRenterId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Quote belongs to another user");
        }
        Instant now = Instant.now();
        if (quote.getUsedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "QUOTE_ALREADY_USED", "Quote has already been used");
        }
        if (quote.getExpiresAt().isBefore(now)) {
            throw new ApiException(HttpStatus.CONFLICT, "QUOTE_EXPIRED", "Quote has expired");
        }
        if (quote.getStartAt().isBefore(now.plus(Duration.ofMinutes(15)))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "START_TOO_SOON",
                    "Booking must start at least 15 minutes from now");
        }

        Asset asset = assetRepository.findByIdForUpdate(quote.getAssetId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found"));
        if (asset.getStatus() != AssetStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, "ASSET_UNAVAILABLE", "Asset is not currently published");
        }
        if (asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "CANNOT_BOOK_OWN_ASSET",
                    "You cannot book your own asset");
        }

        bookingRepository.expireStaleHoldsForAsset(asset.getId(), now);

        boolean overlapsBooking = bookingRepository.existsOverlapping(
                asset.getId(), BLOCKING_STATUSES, quote.getStartAt(), quote.getEndAt());
        boolean overlapsBlock = !blockRepository.findOverlapping(
                asset.getId(), quote.getStartAt(), quote.getEndAt()).isEmpty();
        if (overlapsBooking || overlapsBlock) {
            throw new ApiException(HttpStatus.CONFLICT, "ASSET_UNAVAILABLE", "Selected dates are unavailable");
        }

        Instant holdUntil = minInstant(now.plus(Duration.ofHours(24)), quote.getStartAt());
        BigDecimal upfrontRent = readRentSubtotal(quote.getBreakdown());
        BigDecimal deposit = readDeposit(quote.getBreakdown());
        Booking booking = bookingRepository.save(new Booking(
                asset.getId(), asset.getOwnerId(), actor.id(), quote.getId(),
                quote.getStartAt(), quote.getEndAt(), holdUntil,
                quote.getSnapshot(), upfrontRent, deposit, quote.getExpectedUsage()));

        quote.markUsed(now);
        quoteRepository.save(quote);
        historyRepository.save(new BookingStatusHistory(
                booking.getId(), null, BookingStatus.REQUESTED.name(), actor.id(), null, traceId));

        return toResponse(booking);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingDtos.BookingResponse approve(AuthenticatedUser actor, String bookingId, String traceId) {
        Booking booking = findBooking(bookingId);
        Asset asset = assetRepository.findByIdForUpdate(booking.getAssetId()).orElseThrow();
        if (!asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the asset owner can approve bookings");
        }
        Instant now = Instant.now();
        if (booking.getStatus() != BookingStatus.REQUESTED
                || (booking.getHoldUntil() != null && !booking.getHoldUntil().isAfter(now))) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Booking request is not valid for approval");
        }
        if (booking.getStartAt().isBefore(now.plus(Duration.ofMinutes(15)))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "APPROVAL_DEADLINE_PASSED",
                    "Owner approval requires at least 15 minutes before start");
        }
        booking.setStatus(BookingStatus.APPROVED_PENDING_PAYMENT);
        booking.setHoldUntil(minInstant(now.plus(Duration.ofMinutes(15)), booking.getStartAt()));
        Booking saved = bookingRepository.save(booking);
        historyRepository.save(new BookingStatusHistory(
                saved.getId(), BookingStatus.REQUESTED.name(), saved.getStatus().name(), actor.id(), null, traceId));
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingDtos.BookingResponse reject(
            AuthenticatedUser actor, String bookingId, String reason, String traceId) {
        Booking booking = findBooking(bookingId);
        Asset asset = assetRepository.findByIdForUpdate(booking.getAssetId()).orElseThrow();
        if (!asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the asset owner can reject bookings");
        }
        if (booking.getStatus() != BookingStatus.REQUESTED) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Only REQUESTED bookings can be rejected");
        }
        booking.setStatus(BookingStatus.REJECTED);
        booking.setHoldUntil(null);
        booking.setCancelReason(reason);
        Booking saved = bookingRepository.save(booking);
        historyRepository.save(new BookingStatusHistory(
                saved.getId(), BookingStatus.REQUESTED.name(), saved.getStatus().name(), actor.id(), reason, traceId));
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingDtos.BookingResponse cancel(
            AuthenticatedUser actor, String bookingId, String reason, String traceId) {
        Booking booking = findBooking(bookingId);
        boolean participant = booking.getRenterId().equals(actor.id())
                || booking.getOwnerId().equals(actor.id())
                || actor.hasRole("ADMIN");
        if (!participant) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only participants or admin can cancel");
        }
        if (booking.getStatus() != BookingStatus.REQUESTED
                && booking.getStatus() != BookingStatus.APPROVED_PENDING_PAYMENT
                && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Booking cannot be cancelled in this state");
        }
        String from = booking.getStatus().name();
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setHoldUntil(null);
        booking.setCancelReason(reason);
        Booking saved = bookingRepository.save(booking);
        historyRepository.save(new BookingStatusHistory(
                saved.getId(), from, saved.getStatus().name(), actor.id(), reason, traceId));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingDtos.BookingResponse> list(
            AuthenticatedUser actor, String context, Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        Pageable safe = PageRequest.of(Math.max(pageable.getPageNumber(), 0), size);
        Page<Booking> page = "OWNER".equalsIgnoreCase(context)
                ? bookingRepository.findByOwnerIdOrderByCreatedAtDesc(actor.id(), safe)
                : bookingRepository.findByRenterIdOrderByCreatedAtDesc(actor.id(), safe);
        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public BookingDtos.BookingResponse get(AuthenticatedUser actor, String bookingId) {
        Booking booking = findBooking(bookingId);
        boolean allowed = booking.getRenterId().equals(actor.id())
                || booking.getOwnerId().equals(actor.id())
                || actor.hasRole("ADMIN");
        if (!allowed) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking not found");
        }
        return toResponse(booking);
    }

    private Booking findBooking(String id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking not found"));
    }

    private BigDecimal readRentSubtotal(String breakdownJson) {
        try {
            return objectMapper.readTree(breakdownJson).get("rentSubtotal").decimalValue();
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private BigDecimal readDeposit(String breakdownJson) {
        try {
            return objectMapper.readTree(breakdownJson).get("deposit").decimalValue();
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private Instant minInstant(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JSON", ex);
        }
    }

    private BookingDtos.BookingResponse toResponse(Booking b) {
        return new BookingDtos.BookingResponse(
                b.getId(), b.getAssetId(), b.getOwnerId(), b.getRenterId(), b.getQuoteId(),
                b.getStatus(), b.getStartAt(), b.getEndAt(), b.getOriginalEndAt(), b.getHoldUntil(),
                b.getUpfrontRent().toPlainString(), b.getDeposit().toPlainString(),
                b.getCurrency(), b.getCancelReason(), b.getCreatedAt(), b.getVersion());
    }
}
