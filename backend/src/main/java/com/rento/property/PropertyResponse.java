package com.rento.property;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PropertyResponse(
        Long id,
        Long ownerId,
        String title,
        String description,
        String city,
        String address,
        PropertyType type,
        int bedrooms,
        BigDecimal monthlyRent,
        BigDecimal deposit,
        PropertyStatus status,
        List<PropertyImageResponse> images,
        Instant createdAt,
        Instant updatedAt
) {
    public static PropertyResponse from(Property property, List<PropertyImage> images) {
        return new PropertyResponse(
                property.getId(),
                property.getOwnerId(),
                property.getTitle(),
                property.getDescription(),
                property.getCity(),
                property.getAddress(),
                property.getType(),
                property.getBedrooms(),
                property.getMonthlyRent(),
                property.getDeposit(),
                property.getStatus(),
                images.stream().map(PropertyImageResponse::from).toList(),
                property.getCreatedAt(),
                property.getUpdatedAt()
        );
    }
}
