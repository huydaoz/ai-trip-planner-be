package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripItineraryService {
    private final TripService tripService;
    private final TripStopRepository tripStopRepository;
    private final TripPlanSelectionService planSelectionService;
    private final TripEstimateService tripEstimateService;

    public TripItineraryService(
            TripService tripService,
            TripStopRepository tripStopRepository,
            TripPlanSelectionService planSelectionService,
            TripEstimateService tripEstimateService
    ) {
        this.tripService = tripService;
        this.tripStopRepository = tripStopRepository;
        this.planSelectionService = planSelectionService;
        this.tripEstimateService = tripEstimateService;
    }

    @Transactional
    public TripEstimateResponse updateStops(
            UUID tripId,
            UUID userId,
            String sessionKey,
            TripStopUpdateRequest request
    ) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        tripService.ensureEditable(trip);
        List<TripStopEntity> currentStops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId);
        if (!planSelectionService.matchesStops(trip, currentStops)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Recalculate the trip after changing its selected places before editing stops"
            );
        }

        Map<UUID, TripStopEntity> stopsById = new HashMap<>();
        currentStops.forEach(stop -> stopsById.put(stop.getId(), stop));
        Set<UUID> requestedStopIds = new HashSet<>();
        List<UUID> orderedPlaceIds = request.stops().stream()
                .map(item -> {
                    if (!requestedStopIds.add(item.stopId())) {
                        throw invalidStopOrder();
                    }
                    TripStopEntity stop = stopsById.get(item.stopId());
                    if (stop == null) {
                        throw invalidStopOrder();
                    }
                    return stop.getPlace().getId();
                })
                .toList();
        if (!requestedStopIds.equals(stopsById.keySet())) {
            throw invalidStopOrder();
        }
        Map<UUID, Integer> visitDurations = new HashMap<>();
        request.stops().forEach(item -> visitDurations.put(
                stopsById.get(item.stopId()).getPlace().getId(),
                item.visitDurationMinutes()
        ));
        return tripEstimateService.calculateInOrder(
                tripId,
                userId,
                sessionKey,
                orderedPlaceIds,
                visitDurations
        );
    }

    @Transactional
    public TripResponse finalizeTrip(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        tripService.ensureFinalizable(trip);
        List<TripStopEntity> stops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId);
        if (stops.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Add at least one stop before finalizing the trip");
        }
        if (!planSelectionService.matchesStops(trip, stops)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Recalculate the trip after changing its selected places before finalizing"
            );
        }
        trip.finalizePlan(Instant.now());
        return tripService.toResponse(trip);
    }

    private ApiException invalidStopOrder() {
        return new ApiException(
                HttpStatus.CONFLICT,
                "The stop list must contain every current trip stop exactly once"
        );
    }
}
