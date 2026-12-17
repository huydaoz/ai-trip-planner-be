package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trip_plan_overrides")
public class TripPlanOverrideEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private TripEntity trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private PlaceEntity place;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    private TripPlanOverrideAction action;

    @Column(name = "must_visit")
    private Boolean mustVisit;

    @Column(name = "note", length = 1000)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripPlanOverrideEntity() {
    }

    public TripPlanOverrideEntity(
            UUID id,
            TripEntity trip,
            PlaceEntity place,
            TripPlanOverrideAction action,
            Boolean mustVisit,
            String note,
            Instant createdAt
    ) {
        this.id = id;
        this.trip = trip;
        this.place = place;
        this.action = action;
        this.mustVisit = mustVisit;
        this.note = note;
        this.createdAt = createdAt;
    }

    public TripPlanOverrideEntity(
            TripEntity trip,
            PlaceEntity place,
            TripPlanOverrideAction action,
            Instant createdAt
    ) {
        this(UUID.randomUUID(), trip, place, action, null, null, createdAt);
    }

    public void changeAction(TripPlanOverrideAction action, Instant updatedAt) {
        this.action = action;
        this.createdAt = updatedAt;
    }

    public UUID getId() {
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

    public Boolean getMustVisit() {
        return mustVisit;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}