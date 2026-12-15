package com.huydaoz.aitripplanner.trip;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TripResponse(
        UUID id,
        UUID bucketId,
        String name,
        String originName,
        BigDecimal originLatitude,
        BigDecimal originLongitude,
        Instant startDatetime,
        Integer budgetMinutes,
        TransportMode transportMode,
        TripPace pace,
        TripStatus status,
        boolean overTime,
        Integer overTimeMinutes,
        Integer totalDistanceMeters,
        Integer totalEstimatedMinutes,
        Instant createdAt,
        Instant updatedAt
) {
}
