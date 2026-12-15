package com.huydaoz.aitripplanner.trip;

import java.util.UUID;

public record TripSuggestionDraft(
        AiSuggestionType suggestionType,
        UUID targetStopId,
        UUID suggestedPlaceId,
        String reason
) {
}
