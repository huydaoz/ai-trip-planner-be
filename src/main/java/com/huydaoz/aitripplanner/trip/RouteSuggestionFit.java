package com.huydaoz.aitripplanner.trip;

public record RouteSuggestionFit(
        int distanceToRouteMeters,
        int estimatedAdditionalMinutes,
        int insertionPosition
) {
}
