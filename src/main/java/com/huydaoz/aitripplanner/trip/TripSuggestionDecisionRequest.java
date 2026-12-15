package com.huydaoz.aitripplanner.trip;

import jakarta.validation.constraints.NotNull;

public record TripSuggestionDecisionRequest(
        @NotNull Decision decision
) {
    public enum Decision {
        ACCEPT,
        REJECT
    }
}
