package com.huydaoz.aitripplanner.trip;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TripSuggestionContext(
        Instant startDatetime,
        int budgetMinutes,
        int totalEstimatedMinutes,
        int overTimeMinutes,
        boolean overTime,
        TransportMode transportMode,
        TripPace pace,
        List<TripSuggestionStop> stops,
        List<UUID> removableStopIds,
        List<TripSuggestionPlace> addCandidates,
        List<UUID> stopIds
) {
    public TripSuggestionContext {
        stops = List.copyOf(stops);
        removableStopIds = List.copyOf(removableStopIds);
        addCandidates = List.copyOf(addCandidates);
        stopIds = List.copyOf(stopIds);
    }
}
