package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.time.Instant;
import java.util.UUID;

public record TripSuggestionStop(
        UUID stopId,
        UUID placeId,
        String name,
        PlaceCategory category,
        int position,
        boolean mustVisit,
        int visitDurationMinutes,
        int travelDurationMinutes,
        int waitingMinutes,
        int distanceFromPreviousMeters,
        int detourDistanceMeters,
        Instant plannedStartAt,
        Instant plannedEndAt,
        boolean openingHoursConflict
) {
}
