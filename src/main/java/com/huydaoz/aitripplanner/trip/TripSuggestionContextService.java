package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripSuggestionContextService {
    static final int ROUTE_RADIUS_METERS = 2_000;
    private static final int MAX_ADD_CANDIDATES = 100;

    private final TripService tripService;
    private final TripPlanSelectionService planSelectionService;
    private final TripStopRepository tripStopRepository;
    private final PlaceRepository placeRepository;
    private final AiSuggestionRepository suggestionRepository;
    private final RouteSuggestionCalculator routeSuggestionCalculator;

    public TripSuggestionContextService(
            TripService tripService,
            TripPlanSelectionService planSelectionService,
            TripStopRepository tripStopRepository,
            PlaceRepository placeRepository,
            AiSuggestionRepository suggestionRepository,
            RouteSuggestionCalculator routeSuggestionCalculator
    ) {
        this.tripService = tripService;
        this.planSelectionService = planSelectionService;
        this.tripStopRepository = tripStopRepository;
        this.placeRepository = placeRepository;
        this.suggestionRepository = suggestionRepository;
        this.routeSuggestionCalculator = routeSuggestionCalculator;
    }

    @Transactional(readOnly = true)
    public TripSuggestionContext getContext(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntity(tripId, userId, sessionKey);
        tripService.ensureEditable(trip);
        List<TripStopEntity> stops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId);
        List<UUID> stopIds = stops.stream().map(TripStopEntity::getId).toList();
        if (!planSelectionService.matchesStops(trip, stops)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Recalculate the trip after changing its selected places before generating suggestions"
            );
        }

        List<AiSuggestionEntity> pending = suggestionRepository.findAllByTrip_IdAndStatus(
                tripId,
                AiSuggestionStatus.PENDING
        );
        Set<UUID> pendingRemovalIds = pending.stream()
                .filter(suggestion -> suggestion.getSuggestionType() == AiSuggestionType.REMOVE_STOP)
                .map(AiSuggestionEntity::getTargetStopId)
                .collect(Collectors.toSet());
        Set<UUID> pendingAdditionIds = pending.stream()
                .filter(suggestion -> suggestion.getSuggestionType() == AiSuggestionType.ADD_STOP)
                .map(suggestion -> suggestion.getSuggestedPlace().getId())
                .collect(Collectors.toSet());

        List<TripSuggestionStop> suggestionStops = stops.stream()
                .map(stop -> toSuggestionStop(stop, trip, stops))
                .toList();
        List<UUID> removableStopIds = stops.stream()
                .filter(stop -> !stop.isMustVisit())
                .map(TripStopEntity::getId)
                .filter(stopId -> !pendingRemovalIds.contains(stopId))
                .toList();

        List<TripSuggestionPlace> addCandidates = findAddCandidates(
                trip,
                stops,
                stops.stream().map(stop -> stop.getPlace().getId()).collect(Collectors.toSet()),
                pendingAdditionIds
        );
        return new TripSuggestionContext(
                trip.getStartDatetime(),
                trip.getBudgetMinutes(),
                trip.getTotalEstimatedMinutes(),
                trip.getOverTimeMinutes(),
                trip.isOverTime(),
                trip.getTransportMode(),
                trip.getPace(),
                suggestionStops,
                removableStopIds,
                addCandidates,
                stopIds
        );
    }

    private List<TripSuggestionPlace> findAddCandidates(
            TripEntity trip,
            List<TripStopEntity> stops,
            Set<UUID> currentPlaceIds,
            Set<UUID> pendingAdditionIds
    ) {
        return routeSuggestionCalculator.boundingBox(trip, stops, ROUTE_RADIUS_METERS)
                .map(box -> placeRepository.findAllByLatitudeBetweenAndLongitudeBetween(
                                box.minLatitude(),
                                box.maxLatitude(),
                                box.minLongitude(),
                                box.maxLongitude()
                        ).stream()
                        .filter(place -> !currentPlaceIds.contains(place.getId()))
                        .filter(place -> !pendingAdditionIds.contains(place.getId()))
                        .map(place -> toAddCandidate(trip, stops, place))
                        .flatMap(java.util.Optional::stream)
                        .sorted(Comparator.comparingInt(TripSuggestionPlace::distanceToRouteMeters)
                                .thenComparingInt(TripSuggestionPlace::estimatedAdditionalMinutes)
                                .thenComparing(TripSuggestionPlace::name))
                        .limit(MAX_ADD_CANDIDATES)
                        .toList())
                .orElseGet(List::of);
    }

    private java.util.Optional<TripSuggestionPlace> toAddCandidate(
            TripEntity trip,
            List<TripStopEntity> stops,
            PlaceEntity place
    ) {
        return routeSuggestionCalculator.fit(trip, stops, place, ROUTE_RADIUS_METERS)
                .map(fit -> new TripSuggestionPlace(
                        place.getId(),
                        place.getName(),
                        place.getCategory(),
                        place.getAverageVisitMinutes(),
                        place.getOpenTime(),
                        place.getCloseTime(),
                        place.getTimezoneId(),
                        place.getEstimatedPrice(),
                        fit.distanceToRouteMeters(),
                        fit.estimatedAdditionalMinutes(),
                        fit.insertionPosition()
                ));
    }

    private TripSuggestionStop toSuggestionStop(
            TripStopEntity stop,
            TripEntity trip,
            List<TripStopEntity> stops
    ) {
        PlaceEntity place = stop.getPlace();
        int detourDistanceMeters = routeSuggestionCalculator.detourDistanceIfRemoved(
                trip,
                stops,
                stop.getPosition() - 1
        );
        return new TripSuggestionStop(
                stop.getId(),
                place.getId(),
                stop.getPlaceNameSnapshot(),
                place.getCategory(),
                stop.getPosition(),
                stop.isMustVisit(),
                stop.getVisitDurationMinutes(),
                stop.getTravelDurationMinutes(),
                stop.getWaitingMinutes(),
                stop.getDistanceFromPreviousMeters(),
                detourDistanceMeters,
                stop.getPlannedStartAt(),
                stop.getPlannedEndAt(),
                stop.hasOpeningHoursConflict()
        );
    }
}
