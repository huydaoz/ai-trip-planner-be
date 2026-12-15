package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.user.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trips")
public class TripEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bucket_id")
    private TripBucketEntity bucket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "session_key", length = 128)
    private String sessionKey;

    @Column(length = 200)
    private String name;

    @Column(name = "origin_name", nullable = false, length = 200)
    private String originName;

    @Column(name = "origin_latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal originLatitude;

    @Column(name = "origin_longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal originLongitude;

    @Column(name = "start_datetime", nullable = false)
    private Instant startDatetime;

    @Column(name = "budget_minutes", nullable = false)
    private Integer budgetMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "transport_mode", nullable = false, length = 20)
    private TransportMode transportMode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripPace pace;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripStatus status;

    @Column(name = "is_over_time", nullable = false)
    private boolean overTime;

    @Column(name = "over_time_minutes", nullable = false)
    private Integer overTimeMinutes;

    @Column(name = "total_distance_meters", nullable = false)
    private Integer totalDistanceMeters;

    @Column(name = "total_estimated_minutes", nullable = false)
    private Integer totalEstimatedMinutes;

    @Column(name = "share_token", length = 128, unique = true)
    private String shareToken;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TripEntity() {
    }

    public TripEntity(
            UUID id,
            TripBucketEntity bucket,
            UserEntity user,
            String sessionKey,
            TripConstraintsRequest request,
            Instant now
    ) {
        this.id = id;
        this.bucket = bucket;
        this.user = user;
        this.sessionKey = sessionKey;
        this.createdAt = now;
        this.overTime = false;
        this.overTimeMinutes = 0;
        this.totalDistanceMeters = 0;
        this.totalEstimatedMinutes = 0;
        this.status = TripStatus.DRAFT;
        updateConstraints(request, now);
    }

    public void updateConstraints(TripConstraintsRequest request, Instant now) {
        name = request.name() == null || request.name().isBlank() ? null : request.name().trim();
        originName = request.originName().trim();
        originLatitude = request.originLatitude();
        originLongitude = request.originLongitude();
        startDatetime = request.startDatetime().toInstant();
        budgetMinutes = request.budgetMinutes();
        transportMode = request.transportMode();
        pace = request.pace();
        status = TripStatus.DRAFT;
        overTime = false;
        overTimeMinutes = 0;
        totalDistanceMeters = 0;
        totalEstimatedMinutes = 0;
        updatedAt = now;
    }

    public void transferTo(UserEntity newOwner, TripBucketEntity newBucket, Instant now) {
        user = newOwner;
        sessionKey = null;
        bucket = newBucket;
        updatedAt = now;
    }

    public void updateEstimate(
            int distanceMeters,
            int estimatedMinutes,
            Instant now
    ) {
        totalDistanceMeters = distanceMeters;
        totalEstimatedMinutes = estimatedMinutes;
        overTime = estimatedMinutes > budgetMinutes;
        overTimeMinutes = Math.max(0, estimatedMinutes - budgetMinutes);
        status = TripStatus.OPTIMIZED;
        updatedAt = now;
    }

    public void finalizePlan(Instant now) {
        status = TripStatus.FINALIZED;
        updatedAt = now;
    }

    public void enableSharing(String token, Instant now) {
        if (shareToken == null) {
            shareToken = token;
            updatedAt = now;
        }
    }

    public void revokeSharing(Instant now) {
        if (shareToken != null) {
            shareToken = null;
            updatedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public TripBucketEntity getBucket() {
        return bucket;
    }

    public UserEntity getUser() {
        return user;
    }

    public String getSessionKey() {
        return sessionKey;
    }

    public String getName() {
        return name;
    }

    public String getOriginName() {
        return originName;
    }

    public BigDecimal getOriginLatitude() {
        return originLatitude;
    }

    public BigDecimal getOriginLongitude() {
        return originLongitude;
    }

    public Instant getStartDatetime() {
        return startDatetime;
    }

    public Integer getBudgetMinutes() {
        return budgetMinutes;
    }

    public TransportMode getTransportMode() {
        return transportMode;
    }

    public TripPace getPace() {
        return pace;
    }

    public TripStatus getStatus() {
        return status;
    }

    public boolean isOverTime() {
        return overTime;
    }

    public Integer getOverTimeMinutes() {
        return overTimeMinutes;
    }

    public Integer getTotalDistanceMeters() {
        return totalDistanceMeters;
    }

    public Integer getTotalEstimatedMinutes() {
        return totalEstimatedMinutes;
    }

    public String getShareToken() {
        return shareToken;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
