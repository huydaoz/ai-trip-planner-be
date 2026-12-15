package com.huydaoz.aitripplanner.bucket;

import com.huydaoz.aitripplanner.place.PlaceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "trip_bucket_items")
public class TripBucketItemEntity {

    @EmbeddedId
    private TripBucketItemId id;

    @MapsId("bucketId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bucket_id", nullable = false)
    private TripBucketEntity bucket;

    @MapsId("placeId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "place_id", nullable = false)
    private PlaceEntity place;

    @Column(name = "is_must_visit", nullable = false)
    private boolean mustVisit;

    @Column(length = 1000)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripBucketItemEntity() {
    }

    public TripBucketItemEntity(
            TripBucketEntity bucket,
            PlaceEntity place,
            boolean mustVisit,
            String note,
            Instant createdAt
    ) {
        this.id = new TripBucketItemId(bucket.getId(), place.getId());
        this.bucket = bucket;
        this.place = place;
        this.mustVisit = mustVisit;
        this.note = normalizeNote(note);
        this.createdAt = createdAt;
    }

    public TripBucketItemId getId() {
        return id;
    }

    public TripBucketEntity getBucket() {
        return bucket;
    }

    public PlaceEntity getPlace() {
        return place;
    }

    public boolean isMustVisit() {
        return mustVisit;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void updatePreferences(boolean mustVisit, String note) {
        this.mustVisit = mustVisit;
        this.note = normalizeNote(note);
    }

    public void mergePreferences(TripBucketItemEntity guestItem) {
        mustVisit = mustVisit || guestItem.mustVisit;
        if (note == null || note.isBlank()) {
            note = guestItem.note;
        }
    }

    private String normalizeNote(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
