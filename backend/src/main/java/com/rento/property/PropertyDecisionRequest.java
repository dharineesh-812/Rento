package com.rento.property;

import jakarta.validation.constraints.NotNull;

public record PropertyDecisionRequest(
        @NotNull(message = "Decision is required")
        PropertyDecision decision
) {
}
