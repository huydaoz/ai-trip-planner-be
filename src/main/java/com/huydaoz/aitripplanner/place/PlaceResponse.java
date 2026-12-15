package com.huydaoz.aitripplanner.place;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

public record PlaceResponse(
        UUID id,
        String name,
        PlaceCategory category,
        String description,
        String address,
        String city,
        String district,
        String timezoneId,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer averageVisitMinutes,
        LocalTime openTime,
        LocalTime closeTime,
        BigDecimal estimatedPrice,
        boolean custom,
        Instant createdAt,
        Instant updatedAt
) {
}
