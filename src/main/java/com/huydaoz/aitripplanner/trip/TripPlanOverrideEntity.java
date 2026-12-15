package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceEntity;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "trip_place_overrides")
public class TripPlanOverrideEntity {

    @EmbeddedId
    private TripPlanOverrideId id;

    @MapsId("tripId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private TripEntity trip;

    @MapsId("placeId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "place_id", nullable = false)
    private PlaceEntity place;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TripPlanOverrideAction action;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripPlanOverrideEntity() {
    }

    public TripPlanOverrideEntity(
            TripEntity trip,
            PlaceEntity place,
            TripPlanOverrideAction action,
            Instant now
    ) {
        this.id = new TripPlanOverrideId(trip.getId(), place.getId());
        this.trip = trip;
        this.place = place;
        this.action = action;
        this.createdAt = now;
    }

    public TripPlanOverrideId getId() {
        return id;
    }

    public TripEntity getTrip() {
        return trip;
    }

    public PlaceEntity getPlace() {
        return place;
    }

    public TripPlanOverrideAction getAction() {
        return action;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void changeAction(TripPlanOverrideAction newAction, Instant now) {
        action = newAction;
        createdAt = now;
    }
}
