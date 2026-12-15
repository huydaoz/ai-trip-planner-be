package com.huydaoz.aitripplanner.trip;

public record TripSuggestionDecisionResponse(
        AiSuggestionResponse suggestion,
        TripEstimateResponse estimate
) {
}
