package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trip_stops")
public class TripStopEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private TripEntity trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "place_id", nullable = false)
    private PlaceEntity place;

    @Column(nullable = false)
    private Integer position;

    @Column(name = "place_name_snapshot", nullable = false, length = 200)
    private String placeNameSnapshot;

    @Column(name = "address_snapshot", length = 500)
    private String addressSnapshot;

    @Column(name = "latitude_snapshot", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitudeSnapshot;

    @Column(name = "longitude_snapshot", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitudeSnapshot;

    @Column(name = "is_must_visit", nullable = false)
    private boolean mustVisit;

    @Column(length = 1000)
    private String note;

    @Column(name = "visit_duration_minutes", nullable = false)
    private Integer visitDurationMinutes;

    @Column(name = "travel_duration_minutes", nullable = false)
    private Integer travelDurationMinutes;

    @Column(name = "waiting_minutes", nullable = false)
    private Integer waitingMinutes;

    @Column(name = "distance_from_previous_meters", nullable = false)
    private Integer distanceFromPreviousMeters;

    @Column(name = "planned_start_at")
    private Instant plannedStartAt;

    @Column(name = "planned_end_at")
    private Instant plannedEndAt;

    @Column(name = "opening_hours_conflict", nullable = false)
    private boolean openingHoursConflict;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TripStopEntity() {
    }

    public TripStopEntity(
            TripEntity trip,
            PlaceEntity place,
            int position,
            boolean mustVisit,
            String note,
            int travelDurationMinutes,
            int waitingMinutes,
            int distanceFromPreviousMeters,
            Instant plannedStartAt,
            Instant plannedEndAt,
            boolean openingHoursConflict,
            Instant now
    ) {
        this(
                trip,
                place,
                position,
                mustVisit,
                note,
                place.getAverageVisitMinutes(),
                travelDurationMinutes,
                waitingMinutes,
                distanceFromPreviousMeters,
                plannedStartAt,
                plannedEndAt,
                openingHoursConflict,
                now
        );
    }

    public TripStopEntity(
            TripEntity trip,
            PlaceEntity place,
            int position,
            boolean mustVisit,
            String note,
            int visitDurationMinutes,
            int travelDurationMinutes,
            int waitingMinutes,
            int distanceFromPreviousMeters,
            Instant plannedStartAt,
            Instant plannedEndAt,
            boolean openingHoursConflict,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.trip = trip;
        this.place = place;
        this.position = position;
        this.placeNameSnapshot = place.getName();
        this.addressSnapshot = place.getAddress();
        this.latitudeSnapshot = place.getLatitude();
        this.longitudeSnapshot = place.getLongitude();
        this.mustVisit = mustVisit;
        this.note = note;
        this.visitDurationMinutes = visitDurationMinutes;
        this.travelDurationMinutes = travelDurationMinutes;
        this.waitingMinutes = waitingMinutes;
        this.distanceFromPreviousMeters = distanceFromPreviousMeters;
        this.plannedStartAt = plannedStartAt;
        this.plannedEndAt = plannedEndAt;
        this.openingHoursConflict = openingHoursConflict;
        this.createdAt = now;
        this.updatedAt = now;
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

    public Integer getPosition() {
        return position;
    }

    public String getPlaceNameSnapshot() {
        return placeNameSnapshot;
    }

    public String getAddressSnapshot() {
        return addressSnapshot;
    }

    public BigDecimal getLatitudeSnapshot() {
        return latitudeSnapshot;
    }

    public BigDecimal getLongitudeSnapshot() {
        return longitudeSnapshot;
    }

    public boolean isMustVisit() {
        return mustVisit;
    }

    public String getNote() {
        return note;
    }

    public Integer getVisitDurationMinutes() {
        return visitDurationMinutes;
    }

    public Integer getTravelDurationMinutes() {
        return travelDurationMinutes;
    }

    public Integer getWaitingMinutes() {
        return waitingMinutes;
    }

    public Integer getDistanceFromPreviousMeters() {
        return distanceFromPreviousMeters;
    }

    public Instant getPlannedStartAt() {
        return plannedStartAt;
    }

    public Instant getPlannedEndAt() {
        return plannedEndAt;
    }

    public boolean hasOpeningHoursConflict() {
        return openingHoursConflict;
    }
}
