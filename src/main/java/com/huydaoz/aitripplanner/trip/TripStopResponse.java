package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TripStopResponse(
        UUID id,
        UUID placeId,
        String placeName,
        PlaceCategory category,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        int position,
        boolean mustVisit,
        String note,
        int distanceFromPreviousMeters,
        int travelDurationMinutes,
        int waitingMinutes,
        int visitDurationMinutes,
        Instant plannedStartAt,
        Instant plannedEndAt,
        boolean openingHoursConflict
) {
}
