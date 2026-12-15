package com.huydaoz.aitripplanner.bucket;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class TripBucketItemId implements Serializable {
    @Column(name = "bucket_id")
    private UUID bucketId;

    @Column(name = "place_id")
    private UUID placeId;

    protected TripBucketItemId() {
    }

    public TripBucketItemId(UUID bucketId, UUID placeId) {
        this.bucketId = bucketId;
        this.placeId = placeId;
    }

    public UUID getBucketId() {
        return bucketId;
    }

    public UUID getPlaceId() {
        return placeId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof TripBucketItemId that)) {
            return false;
        }
        return Objects.equals(bucketId, that.bucketId)
                && Objects.equals(placeId, that.placeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bucketId, placeId);
    }
}
