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
@Table(name = "ai_suggestions")
public class AiSuggestionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private TripEntity trip;

    @Enumerated(EnumType.STRING)
    @Column(name = "suggestion_type", nullable = false, length = 20)
    private AiSuggestionType suggestionType;

    @Column(name = "target_stop_id")
    private UUID targetStopId;

    @Column(name = "target_stop_id_snapshot")
    private UUID targetStopIdSnapshot;

    @Column(name = "target_stop_name_snapshot", length = 200)
    private String targetStopNameSnapshot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "suggested_place_id")
    private PlaceEntity suggestedPlace;

    @Column(nullable = false, length = 2000)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiSuggestionStatus status;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AiSuggestionEntity() {
    }

    public AiSuggestionEntity(
            TripEntity trip,
            AiSuggestionType suggestionType,
            UUID targetStopId,
            PlaceEntity suggestedPlace,
            String reason,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.trip = trip;
        this.suggestionType = suggestionType;
        this.targetStopId = targetStopId;
        this.suggestedPlace = suggestedPlace;
        this.reason = reason;
        this.status = AiSuggestionStatus.PENDING;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public TripEntity getTrip() {
        return trip;
    }

    public AiSuggestionType getSuggestionType() {
        return suggestionType;
    }

    public UUID getTargetStopId() {
        return targetStopId == null ? targetStopIdSnapshot : targetStopId;
    }

    public UUID getActiveTargetStopId() {
        return targetStopId;
    }

    public String getTargetStopNameSnapshot() {
        return targetStopNameSnapshot;
    }

    public PlaceEntity getSuggestedPlace() {
        return suggestedPlace;
    }

    public String getReason() {
        return reason;
    }

    public AiSuggestionStatus getStatus() {
        return status;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void decide(AiSuggestionStatus decision, TripStopEntity targetStop, Instant now) {
        if (decision != AiSuggestionStatus.ACCEPTED && decision != AiSuggestionStatus.REJECTED) {
            throw new IllegalArgumentException("A suggestion decision must be ACCEPTED or REJECTED");
        }
        if (suggestionType == AiSuggestionType.REMOVE_STOP) {
            if (targetStop == null || !targetStop.getId().equals(targetStopId)) {
                throw new IllegalArgumentException("The remove suggestion target does not match");
            }
            targetStopIdSnapshot = targetStop.getId();
            targetStopNameSnapshot = targetStop.getPlaceNameSnapshot();
            targetStopId = null;
        } else if (targetStop != null) {
            throw new IllegalArgumentException("An add suggestion cannot target a trip stop");
        }
        status = decision;
        decidedAt = now;
    }
}
