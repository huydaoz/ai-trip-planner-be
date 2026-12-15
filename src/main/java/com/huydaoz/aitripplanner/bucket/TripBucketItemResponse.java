package com.huydaoz.aitripplanner.bucket;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TripBucketItemResponse(
        UUID placeId,
        String name,
        PlaceCategory category,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer averageVisitMinutes,
        boolean mustVisit,
        String note,
        Instant addedAt
) {
}
