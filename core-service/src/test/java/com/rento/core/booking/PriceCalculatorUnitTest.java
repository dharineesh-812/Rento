package com.rento.core.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rento.core.api.ApiException;
import com.rento.core.booking.domain.DurationUnit;
import com.rento.core.booking.domain.PricingModel;
import com.rento.core.booking.domain.UsageUnit;
import com.rento.core.booking.service.PriceCalculator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class PriceCalculatorUnitTest {

    @Test
    void t08CameraHourlyCeilingExample() {
        var rule = simpleRule(PricingModel.DURATION, DurationUnit.HOUR, "100.0000", "0.00", 0, 0);
        Instant start = Instant.parse("2027-02-01T10:00:00Z");
        Instant end = Instant.parse("2027-02-01T12:05:00Z");
        var res = PriceCalculator.calculateQuote(rule, start, end, BigDecimal.ZERO, 1000);
        assertThat(res.units()).isEqualTo(3);
        assertThat(res.base()).isEqualByComparingTo("300.00");
    }

    @Test
    void t08BikeHybridUsageAndUpfrontRefundExample() {
        var rule = new PriceCalculator.RuleSpec(
                PricingModel.USAGE_HYBRID, DurationUnit.DAY, new BigDecimal("500.0000"),
                1, 30, BigDecimal.ZERO, UsageUnit.KM, new BigDecimal("100.000"), new BigDecimal("5.0000"),
                null, 0, new BigDecimal("1000.00"), 15, new BigDecimal("50.0000"), null);
        Instant start = Instant.parse("2027-02-01T00:00:00Z");
        Instant end = Instant.parse("2027-02-03T00:00:00Z");

        var quote = PriceCalculator.calculateQuote(rule, start, end, new BigDecimal("200"), 1000);
        assertThat(quote.totalDue()).isEqualByComparingTo("2000.00");

        var fin = PriceCalculator.calculateFinal(rule, start, end, new BigDecimal("250"), end, 1000);
        assertThat(fin.base()).isEqualByComparingTo("1000.00");
        assertThat(fin.usageCharge()).isEqualByComparingTo("250.00");
        assertThat(fin.rentSubtotal()).isEqualByComparingTo("1250.00");
        assertThat(fin.platformFee()).isEqualByComparingTo("125.00");
        assertThat(fin.ownerEarnings()).isEqualByComparingTo("1125.00");
        assertThat(quote.totalDue().subtract(fin.rentSubtotal())).isEqualByComparingTo("750.00");
    }

    @Test
    void t08GracePeriodAndLateFeeBoundaries() {
        var rule = new PriceCalculator.RuleSpec(
                PricingModel.DURATION, DurationUnit.DAY, new BigDecimal("500.0000"),
                1, 30, BigDecimal.ZERO, UsageUnit.NONE, BigDecimal.ZERO, BigDecimal.ZERO,
                null, 0, BigDecimal.ZERO, 15, new BigDecimal("50.0000"), null);
        Instant start = Instant.parse("2027-02-01T00:00:00Z");
        Instant due = Instant.parse("2027-02-02T00:00:00Z");

        var onTime = PriceCalculator.calculateFinal(rule, start, due, BigDecimal.ZERO,
                due.plusSeconds(10 * 60), 1000);
        assertThat(onTime.lateFee()).isEqualByComparingTo("0.00");

        var late = PriceCalculator.calculateFinal(rule, start, due, BigDecimal.ZERO,
                due.plusSeconds(16 * 60), 1000);
        assertThat(late.lateFee()).isEqualByComparingTo("50.00");
    }

    @Test
    void t08SevenDayDiscountAndEventAndMonthClampingAndNegativeRejection() {
        var discRule = simpleRule(PricingModel.DURATION, DurationUnit.DAY, "200.0000", "0.00", 7, 500);
        Instant s = Instant.parse("2027-02-01T00:00:00Z");
        var disc = PriceCalculator.calculateQuote(discRule, s, s.plusSeconds(7 * 86400L), BigDecimal.ZERO, 1000);
        assertThat(disc.rentSubtotal()).isEqualByComparingTo("1330.00");

        var eventRule = new PriceCalculator.RuleSpec(
                PricingModel.EVENT, DurationUnit.EVENT, new BigDecimal("2000.0000"),
                1, 1, BigDecimal.ZERO, UsageUnit.NONE, BigDecimal.ZERO, BigDecimal.ZERO,
                null, 0, BigDecimal.ZERO, 15, BigDecimal.ZERO, 8);
        var ev = PriceCalculator.calculateQuote(eventRule, s, s.plusSeconds(4 * 3600L), BigDecimal.ZERO, 1000);
        assertThat(ev.rentSubtotal()).isEqualByComparingTo("2000.00");

        var monthRule = simpleRule(PricingModel.DURATION, DurationUnit.MONTH, "10000.0000", "0.00", 0, 0);
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant jan31 = LocalDateTime.of(2027, 1, 31, 10, 0).atZone(ist).toInstant();
        Instant feb28 = LocalDateTime.of(2027, 2, 28, 10, 0).atZone(ist).toInstant();
        assertThat(PriceCalculator.calculateQuote(monthRule, jan31, feb28, BigDecimal.ZERO, 1000).units())
                .isEqualTo(1);

        assertThatThrownBy(() -> PriceCalculator.calculateQuote(discRule, s, s.plusSeconds(3600),
                new BigDecimal("-1"), 1000))
                .isInstanceOf(ApiException.class);
    }

    private PriceCalculator.RuleSpec simpleRule(
            PricingModel model, DurationUnit unit, String rate, String deposit,
            Integer discThreshold, int discBps) {
        return new PriceCalculator.RuleSpec(
                model, unit, new BigDecimal(rate), 1, 365, BigDecimal.ZERO,
                UsageUnit.NONE, BigDecimal.ZERO, BigDecimal.ZERO,
                discThreshold, discBps, new BigDecimal(deposit), 15, BigDecimal.ZERO, null);
    }
}
