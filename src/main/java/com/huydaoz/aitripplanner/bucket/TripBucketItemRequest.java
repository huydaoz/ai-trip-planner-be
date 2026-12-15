package com.huydaoz.aitripplanner.bucket;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record TripBucketItemRequest(
        @NotNull UUID placeId,
        boolean mustVisit,
        @Size(max = 1000) String note
) {
}
