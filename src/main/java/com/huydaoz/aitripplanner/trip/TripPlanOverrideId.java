package com.huydaoz.aitripplanner.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class TripPlanOverrideId implements Serializable {
    private static final long serialVersionUID = 1L;

    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "place_id")
    private UUID placeId;

    protected TripPlanOverrideId() {
    }

    public TripPlanOverrideId(UUID tripId, UUID placeId) {
        this.tripId = tripId;
        this.placeId = placeId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public UUID getPlaceId() {
        return placeId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof TripPlanOverrideId that)) {
            return false;
        }
        return Objects.equals(tripId, that.tripId) && Objects.equals(placeId, that.placeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tripId, placeId);
    }
}
