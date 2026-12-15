package com.huydaoz.aitripplanner.trip;

import java.time.Instant;
import java.util.UUID;

public record AiSuggestionResponse(
        UUID id,
        AiSuggestionType suggestionType,
        UUID targetStopId,
        String targetStopName,
        UUID suggestedPlaceId,
        String suggestedPlaceName,
        String reason,
        AiSuggestionStatus status,
        Instant createdAt,
        Instant decidedAt
) {
}
