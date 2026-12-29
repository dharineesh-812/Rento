package com.rento.property;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record PropertyRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 4000, message = "Description must be at most 4000 characters")
        String description,

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must be at most 100 characters")
        String city,

        @NotBlank(message = "Address is required")
        @Size(max = 255, message = "Address must be at most 255 characters")
        String address,

        @NotNull(message = "Property type is required")
        PropertyType type,

        @Min(value = 0, message = "Bedrooms cannot be negative")
        int bedrooms,

        @NotNull(message = "Monthly rent is required")
        @DecimalMin(value = "0.01", message = "Monthly rent must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "Monthly rent must have up to 8 integer digits and 2 decimals")
        BigDecimal monthlyRent,

        @NotNull(message = "Deposit is required")
        @DecimalMin(value = "0.00", message = "Deposit cannot be negative")
        @Digits(integer = 8, fraction = 2, message = "Deposit must have up to 8 integer digits and 2 decimals")
        BigDecimal deposit
) {
}
