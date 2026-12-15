package com.huydaoz.aitripplanner.trip;

import java.time.Instant;
import java.util.List;

public record TripOptimizationContext(
        Instant startDatetime,
        int budgetMinutes,
        TransportMode transportMode,
        TripPace pace,
        List<TripOptimizationStop> stops,
        List<TripOptimizationLeg> travelEstimates
) {
    public TripOptimizationContext {
        stops = List.copyOf(stops);
        travelEstimates = List.copyOf(travelEstimates);
    }
}
