package com.huydaoz.aitripplanner.trip;

import java.util.List;
import java.util.UUID;

public record TripEstimateResponse(
        UUID tripId,
        List<TripStopResponse> stops,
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
