package com.rento.property;

import java.math.BigDecimal;

public record PropertySearchCriteria(
        String city,
        PropertyType type,
        Integer bedrooms,
        BigDecimal minRent,
        BigDecimal maxRent
) {
}
