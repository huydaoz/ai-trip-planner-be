package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

public record TripSuggestionPlace(
        UUID placeId,
        String name,
        PlaceCategory category,
        int visitDurationMinutes,
        LocalTime openTime,
        LocalTime closeTime,
        String timezoneId,
        BigDecimal estimatedPrice,
        int distanceToRouteMeters,
        int estimatedAdditionalMinutes,
        int insertionPosition
) {
}
