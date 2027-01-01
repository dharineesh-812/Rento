package com.rento.core.booking.api;

import com.rento.core.booking.domain.BookingStatus;
import com.rento.core.booking.domain.DurationUnit;
import com.rento.core.booking.domain.PricingModel;
import com.rento.core.booking.domain.UsageUnit;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class BookingDtos {

    private BookingDtos() {
    }

    public record CreatePricingRuleRequest(
            @NotNull PricingModel model,
            @NotNull DurationUnit durationUnit,
            @NotNull @DecimalMin("0.0000") BigDecimal unitRate,
            @Min(1) int minUnits,
            @Min(1) @Max(365) int maxUnits,
            @NotNull @DecimalMin("0.00") BigDecimal minCharge,
            @NotNull UsageUnit usageUnit,
            @NotNull @DecimalMin("0.000") BigDecimal includedQtyPerUnit,
            @NotNull @DecimalMin("0.0000") BigDecimal usageRate,
            Integer discountThreshold,
            @Min(0) @Max(10000) int discountBps,
            @NotNull @DecimalMin("0.00") BigDecimal deposit,
            @Min(0) int graceMinutes,
            @NotNull @DecimalMin("0.0000") BigDecimal lateHourlyRate,
            Integer eventMaxHours
    ) {
    }

    public record PricingRuleResponse(
            String id, String assetId, int ruleVersion, PricingModel model, DurationUnit durationUnit,
            String unitRate, String deposit
    ) {
    }

    public record CreateQuoteRequest(
            @NotBlank String assetId,
            @NotNull Instant startAt,
            @NotNull Instant endAt,
            @DecimalMin("0.000") BigDecimal expectedUsage
    ) {
    }

    public record QuoteResponse(
            String quoteId,
            String assetId,
            Instant startAt,
            Instant endAt,
            int ruleVersion,
            Instant expiresAt,
            String currency,
            int units,
            String base,
            String discount,
            String estimatedUsage,
            String minimumAdjustment,
            String rentSubtotal,
            String deposit,
            String totalDue,
            int commissionBps
    ) {
    }

    public record CreateBookingRequest(@NotBlank String quoteId) {
    }

    public record ReasonRequest(@Size(max = 1000) String reason) {
    }

    public record BookingResponse(
            String id,
            String assetId,
            String ownerId,
            String renterId,
            String quoteId,
            BookingStatus status,
            Instant startAt,
            Instant endAt,
            Instant originalEndAt,
            Instant holdUntil,
            String upfrontRent,
            String deposit,
            String currency,
            String cancelReason,
            Instant createdAt,
            Long version
    ) {
    }
}
