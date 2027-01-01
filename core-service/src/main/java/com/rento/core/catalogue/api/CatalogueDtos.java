package com.rento.core.catalogue.api;

import com.rento.core.catalogue.domain.AssetModerationDecision;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.catalogue.domain.AttributeValueType;
import com.rento.core.catalogue.domain.CategoryStatus;
import com.rento.core.catalogue.domain.ConditionCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class CatalogueDtos {

    private CatalogueDtos() {
    }

    public record CreateCategoryRequest(
            @NotBlank @Size(max = 60) String code,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 1000) String description,
            @NotEmpty List<String> allowedUnits,
            @Size(max = 1000) String eligibilityNote
    ) {
    }

    public record UpdateCategoryRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull CategoryStatus status,
            @Size(max = 1000) String description,
            @NotNull Long version
    ) {
    }

    public record CreateAttributeRequest(
            @NotBlank @Size(max = 60) String code,
            @NotBlank @Size(max = 100) String name,
            @NotNull AttributeValueType valueType,
            boolean required,
            boolean searchable,
            Map<String, Object> constraints,
            int position
    ) {
    }

    public record AttributeResponse(
            String id,
            String code,
            String name,
            AttributeValueType valueType,
            boolean required,
            boolean searchable,
            boolean active,
            String constraintsJson,
            int position,
            Long version
    ) {
    }

    public record CategoryResponse(
            String id,
            String code,
            String name,
            String description,
            CategoryStatus status,
            int schemaVersion,
            String allowedUnitsJson,
            String eligibilityNote,
            Long version,
            List<AttributeResponse> attributes
    ) {
    }

    public record AttributeValueInput(@NotBlank String attributeId, Object value) {
    }

    public record CreateAssetRequest(
            @NotBlank String categoryId,
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 4000) String description,
            @NotNull ConditionCode conditionCode,
            @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal replacementValue
    ) {
    }

    public record UpdateAssetRequest(
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 4000) String description,
            @NotNull ConditionCode conditionCode,
            @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal replacementValue,
            List<AttributeValueInput> attributeValues,
            @NotNull Long version
    ) {
    }

    public record LocationRequest(
            @NotBlank @Size(max = 80) String city,
            @NotBlank @Size(max = 100) String locality,
            @NotBlank @Size(max = 80) String state,
            @NotBlank @Size(max = 12) String postalCode,
            @NotBlank @Size(max = 300) String pickupAddress,
            BigDecimal publicLat,
            BigDecimal publicLng
    ) {
    }

    public record LocationResponse(
            String city, String locality, String state, String postalCode,
            String pickupAddress, BigDecimal publicLat, BigDecimal publicLng
    ) {
    }

    public record AssetImageResponse(
            String id, String url, String mimeType, int bytes, int position, String altText
    ) {
    }

    public record AssetAttributeValueResponse(String attributeId, String code, Object value) {
    }

    public record AssetResponse(
            String id,
            String ownerId,
            String categoryId,
            String categoryCode,
            int categoryVersion,
            String title,
            String description,
            ConditionCode conditionCode,
            String replacementValue,
            AssetStatus status,
            String moderationReason,
            Long version,
            LocationResponse location,
            List<AssetAttributeValueResponse> attributeValues,
            List<AssetImageResponse> images,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record VersionRequest(@NotNull Long version, @Size(max = 1000) String reason) {
    }

    public record AssetDecisionRequest(
            @NotNull AssetModerationDecision decision,
            @NotBlank @Size(max = 1000) String reason,
            @NotNull Long version
    ) {
    }
}
