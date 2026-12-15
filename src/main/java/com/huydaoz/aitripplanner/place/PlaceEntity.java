package com.huydaoz.aitripplanner.place;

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
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "places")
public class PlaceEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlaceCategory category;

    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 500)
    private String address;

    @Column(length = 120)
    private String city;

    @Column(length = 120)
    private String district;

    @Column(name = "timezone_id", nullable = false, length = 64)
    private String timezoneId;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "average_visit_minutes", nullable = false)
    private Integer averageVisitMinutes;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "estimated_price", precision = 12, scale = 2)
    private BigDecimal estimatedPrice;

    @Column(name = "is_custom", nullable = false)
    private boolean custom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private UserEntity createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PlaceEntity() {
    }

    public PlaceEntity(UUID id, PlaceUpsertRequest request, UserEntity createdBy, Instant now) {
        this.id = id;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.custom = true;
        updateFrom(request, now);
    }

    public void updateFrom(PlaceUpsertRequest request, Instant now) {
        name = request.name().trim();
        category = request.category();
        description = trimToNull(request.description());
        address = trimToNull(request.address());
        city = trimToNull(request.city());
        district = trimToNull(request.district());
        timezoneId = request.timezoneId().trim();
        latitude = request.latitude();
        longitude = request.longitude();
        averageVisitMinutes = request.averageVisitMinutes();
        openTime = request.openTime();
        closeTime = request.closeTime();
        estimatedPrice = request.estimatedPrice();
        updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public PlaceCategory getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public String getDistrict() {
        return district;
    }

    public String getTimezoneId() {
        return timezoneId;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public Integer getAverageVisitMinutes() {
        return averageVisitMinutes;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public BigDecimal getEstimatedPrice() {
        return estimatedPrice;
    }

    public boolean isCustom() {
        return custom;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
