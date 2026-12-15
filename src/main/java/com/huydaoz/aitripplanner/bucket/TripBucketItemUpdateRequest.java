package com.huydaoz.aitripplanner.bucket;

import jakarta.validation.constraints.Size;

public record TripBucketItemUpdateRequest(
        boolean mustVisit,
        @Size(max = 1000) String note
) {
}
