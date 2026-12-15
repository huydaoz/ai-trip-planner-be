package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.time.LocalTime;
import java.util.UUID;

public record TripOptimizationStop(
        UUID placeId,
        String name,
        PlaceCategory category,
        int visitDurationMinutes,
        LocalTime openTime,
        LocalTime closeTime,
        String timezoneId,
        boolean mustVisit
) {
}
