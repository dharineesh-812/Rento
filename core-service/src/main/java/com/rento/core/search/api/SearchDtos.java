package com.rento.core.search.api;

import com.rento.core.catalogue.domain.ConditionCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class SearchDtos {

    private SearchDtos() {
    }

    public record AssetCard(
            String id,
            String title,
            String categoryId,
            String categoryCode,
            String city,
            String locality,
            String imageUrl,
            ConditionCode conditionCode
    ) {
    }

    public record AvailabilityInterval(Instant startAt, Instant endAt, String kind) {
    }

    public record CreateBlockRequest(
            @NotNull Instant startAt,
            @NotNull Instant endAt,
            @NotBlank @Size(max = 200) String reason
    ) {
    }

    public record BlockResponse(String id, String assetId, Instant startAt, Instant endAt, String reason, String kind) {
    }

    public record SearchCriteria(
            String keyword,
            String categoryId,
            String city,
            String unit,
            BigDecimal minRate,
            BigDecimal maxRate,
            Instant startAt,
            Instant endAt,
            ConditionCode condition,
            String sort
    ) {
    }
}
