package com.huydaoz.aitripplanner.trip;

import java.util.UUID;

public record TripOptimizationLeg(
        UUID fromPlaceId,
        UUID toPlaceId,
        boolean fromOrigin,
        int distanceMeters,
        int travelDurationMinutes
) {
}
