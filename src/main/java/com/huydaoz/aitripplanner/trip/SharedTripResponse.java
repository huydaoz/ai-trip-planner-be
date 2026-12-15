package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SharedTripResponse(
        SharedTripDetails trip,
        SharedTripItinerary itinerary
) {
    public record SharedTripDetails(
            String name,
            String originName,
            BigDecimal originLatitude,
            BigDecimal originLongitude,
            Instant startDatetime,
            int budgetMinutes,
            TransportMode transportMode,
            TripStatus status,
            boolean overTime,
            int overTimeMinutes,
            int totalDistanceMeters,
            int totalEstimatedMinutes
    ) {
    }

    public record SharedTripItinerary(
            List<SharedTripStop> stops,
            int totalDistanceMeters,
            int totalTravelMinutes,
            int totalWaitingMinutes,
            int totalVisitMinutes,
            int totalEstimatedMinutes,
            int budgetMinutes,
            boolean overTime,
            int overTimeMinutes,
            List<String> openingHoursConflicts
    ) {
    }

    public record SharedTripStop(
            String placeName,
            PlaceCategory category,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            int position,
            boolean mustVisit,
            int distanceFromPreviousMeters,
            int travelDurationMinutes,
            int waitingMinutes,
            int visitDurationMinutes,
            Instant plannedStartAt,
            Instant plannedEndAt,
            boolean openingHoursConflict
    ) {
    }
}
