package com.huydaoz.aitripplanner.bucket;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TripBucketResponse(
        UUID id,
        String sessionKey,
        List<TripBucketItemResponse> items,
        Instant updatedAt
) {
}
