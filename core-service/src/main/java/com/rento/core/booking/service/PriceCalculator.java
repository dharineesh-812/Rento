package com.rento.core.booking.service;

import com.rento.core.api.ApiException;
import com.rento.core.booking.domain.DurationUnit;
import com.rento.core.booking.domain.PricingModel;
import com.rento.core.booking.domain.UsageUnit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.springframework.http.HttpStatus;

/**
 * Pure deterministic tariff engine implementing Blueprint v2.0 Section 6.
 * Uses BigDecimal with HALF_UP rounding to 2 decimal places — zero floating point.
 */
public final class PriceCalculator {

    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal BPS_DENOM = new BigDecimal("10000");
    private static final BigDecimal MAX_DEMO_TOTAL = new BigDecimal("1000000.00");
    private static final long MAX_DAYS = 365;

    private PriceCalculator() {
    }

    public record RuleSpec(
            PricingModel model,
            DurationUnit durationUnit,
            BigDecimal unitRate,
            int minUnits,
            int maxUnits,
            BigDecimal minCharge,
            UsageUnit usageUnit,
            BigDecimal includedQtyPerUnit,
            BigDecimal usageRate,
            Integer discountThreshold,
            int discountBps,
            BigDecimal deposit,
            int graceMinutes,
            BigDecimal lateHourlyRate,
            Integer eventMaxHours
    ) {
    }

    public record QuoteBreakdown(
            int units,
            BigDecimal base,
            BigDecimal discount,
            BigDecimal netBase,
            BigDecimal includedAllowance,
            BigDecimal usageCharge,
            BigDecimal minimumAdjustment,
            BigDecimal lateFee,
            BigDecimal rentSubtotal,
            BigDecimal deposit,
            BigDecimal totalDue,
            BigDecimal platformFee,
            BigDecimal ownerEarnings,
            int commissionBps
    ) {
    }

    public static QuoteBreakdown calculateQuote(
            RuleSpec rule, Instant startAt, Instant endAt, BigDecimal expectedUsage, int commissionBps) {
        return calculateInternal(rule, startAt, endAt, expectedUsage, null, commissionBps);
    }

    public static QuoteBreakdown calculateFinal(
            RuleSpec rule, Instant startAt, Instant dueEndAt, BigDecimal actualUsage,
            Instant actualReturnAt, int commissionBps) {
        return calculateInternal(rule, startAt, dueEndAt, actualUsage, actualReturnAt, commissionBps);
    }

    private static QuoteBreakdown calculateInternal(
            RuleSpec rule, Instant startAt, Instant endAt, BigDecimal usageQty,
            Instant actualReturnAt, int commissionBps) {
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "endAt must be strictly after startAt");
        }
        Duration elapsed = Duration.between(startAt, endAt);
        if (elapsed.toSeconds() > MAX_DAYS * 86400L) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Rental interval exceeds 365 days");
        }
        BigDecimal qty = usageQty == null ? BigDecimal.ZERO : usageQty;
        if (qty.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_USAGE", "Usage quantity cannot be negative");
        }
        if (rule.unitRate().signum() < 0 || rule.deposit().signum() < 0 || rule.minCharge().signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RATE", "Rates and deposit cannot be negative");
        }

        int units = computeUnits(rule, startAt, endAt, elapsed);
        if (units <= 0 || units < rule.minUnits() || units > rule.maxUnits()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "UNIT_BOUNDS_VIOLATION",
                    "Requested duration units (" + units + ") outside allowed range ["
                            + rule.minUnits() + ", " + rule.maxUnits() + "]");
        }

        BigDecimal base = round2(rule.unitRate().multiply(BigDecimal.valueOf(units)));
        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (rule.discountThreshold() != null && rule.discountBps() > 0 && units >= rule.discountThreshold()) {
            discount = round2(base.multiply(BigDecimal.valueOf(rule.discountBps())).divide(BPS_DENOM, 10, RoundingMode.HALF_UP));
        }
        BigDecimal netBase = round2(base.subtract(discount));

        BigDecimal includedAllowance = rule.includedQtyPerUnit().multiply(BigDecimal.valueOf(units));
        BigDecimal usageCharge = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (rule.model() == PricingModel.USAGE_HYBRID && rule.usageUnit() != UsageUnit.NONE) {
            BigDecimal billableExtra = qty.subtract(includedAllowance).max(BigDecimal.ZERO);
            usageCharge = round2(billableExtra.multiply(rule.usageRate()));
        }

        BigDecimal minAdj = rule.minCharge().subtract(netBase).subtract(usageCharge).max(BigDecimal.ZERO);
        minAdj = round2(minAdj);

        BigDecimal lateFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (actualReturnAt != null && rule.lateHourlyRate().signum() > 0) {
            Instant graceDeadline = endAt.plusSeconds(rule.graceMinutes() * 60L);
            long lateSeconds = Duration.between(graceDeadline, actualReturnAt).toSeconds();
            if (lateSeconds > 0) {
                long lateHours = (lateSeconds + 3599L) / 3600L;
                lateFee = round2(rule.lateHourlyRate().multiply(BigDecimal.valueOf(lateHours)));
            }
        }

        BigDecimal rentSubtotal = round2(netBase.add(usageCharge).add(minAdj).add(lateFee));
        BigDecimal deposit = round2(rule.deposit());
        BigDecimal totalDue = round2(rentSubtotal.add(deposit));
        if (totalDue.compareTo(MAX_DEMO_TOTAL) > 0) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "MAX_TOTAL_EXCEEDED",
                    "Total exceeds demo limit of 1,000,000 INR");
        }

        BigDecimal platformFee = round2(
                rentSubtotal.multiply(BigDecimal.valueOf(commissionBps)).divide(BPS_DENOM, 10, RoundingMode.HALF_UP));
        BigDecimal ownerEarnings = round2(rentSubtotal.subtract(platformFee));

        return new QuoteBreakdown(units, base, discount, netBase, includedAllowance,
                usageCharge, minAdj, lateFee, rentSubtotal, deposit, totalDue, platformFee, ownerEarnings, commissionBps);
    }

    private static int computeUnits(RuleSpec rule, Instant startAt, Instant endAt, Duration elapsed) {
        long seconds = elapsed.toSeconds();
        return switch (rule.durationUnit()) {
            case HOUR -> (int) ((seconds + 3599L) / 3600L);
            case DAY -> (int) ((seconds + 86399L) / 86400L);
            case WEEK -> (int) ((seconds + 604799L) / 604800L);
            case EVENT -> {
                if (rule.eventMaxHours() != null && seconds > rule.eventMaxHours() * 3600L) {
                    throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "EVENT_MAX_HOURS_EXCEEDED",
                            "Event duration exceeds maximum allowed hours (" + rule.eventMaxHours() + ")");
                }
                yield 1;
            }
            case MONTH -> {
                ZonedDateTime start = startAt.atZone(KOLKATA);
                ZonedDateTime end = endAt.atZone(KOLKATA);
                int m = 1;
                while (start.plusMonths(m).isBefore(end) && m <= 24) {
                    m++;
                }
                yield m;
            }
        };
    }

    public static BigDecimal round2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
