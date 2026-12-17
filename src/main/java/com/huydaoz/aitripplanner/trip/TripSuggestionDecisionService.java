package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripSuggestionDecisionService {
    private final TripService tripService;
    private final TripPlanSelectionService planSelectionService;
    private final TripPlanOverrideRepository overrideRepository;
    private final TripStopRepository tripStopRepository;
    private final AiSuggestionRepository suggestionRepository;
    private final TripEstimateService tripEstimateService;
    private final RouteSuggestionCalculator routeSuggestionCalculator;

    public TripSuggestionDecisionService(
            TripService tripService,
            TripPlanSelectionService planSelectionService,
            TripPlanOverrideRepository overrideRepository,
            TripStopRepository tripStopRepository,
            AiSuggestionRepository suggestionRepository,
            TripEstimateService tripEstimateService,
            RouteSuggestionCalculator routeSuggestionCalculator
    ) {
        this.tripService = tripService;
        this.planSelectionService = planSelectionService;
        this.overrideRepository = overrideRepository;
        this.tripStopRepository = tripStopRepository;
        this.suggestionRepository = suggestionRepository;
        this.tripEstimateService = tripEstimateService;
        this.routeSuggestionCalculator = routeSuggestionCalculator;
    }

    @Transactional(readOnly = true)
    public List<AiSuggestionResponse> list(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntity(tripId, userId, sessionKey);
        Map<UUID, TripStopEntity> stopsById = tripStopRepository
                .findAllByTrip_IdOrderByPositionAsc(trip.getId())
                .stream()
                .collect(Collectors.toMap(TripStopEntity::getId, stop -> stop));
        return suggestionRepository.findAllByTrip_IdOrderByCreatedAtDesc(tripId).stream()
                .map(suggestion -> toResponse(suggestion, stopsById))
                .toList();
    }

    @Transactional
    public TripSuggestionDecisionResponse decide(
            UUID tripId,
            UUID suggestionId,
            UUID userId,
            String sessionKey,
            TripSuggestionDecisionRequest request
    ) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        AiSuggestionEntity suggestion = suggestionRepository.findByIdAndTrip_Id(suggestionId, tripId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Suggestion not found"));
        if (suggestion.getStatus() != AiSuggestionStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Suggestion has already been decided");
        }

        List<TripStopEntity> stops = tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId);
        if (request.decision() == TripSuggestionDecisionRequest.Decision.REJECT) {
            TripStopEntity targetStop = suggestion.getSuggestionType() == AiSuggestionType.REMOVE_STOP
                    ? findTargetStop(suggestion, stops)
                    : null;
            suggestion.decide(AiSuggestionStatus.REJECTED, targetStop, Instant.now());
            return new TripSuggestionDecisionResponse(
                    toResponse(suggestion, stopsById(stops)),
                    null
            );
        }
        tripService.ensureEditable(trip);
        ensureCurrentPlan(trip, stops);

        List<UUID> orderedPlaceIds = new ArrayList<>(
                stops.stream().map(stop -> stop.getPlace().getId()).toList()
        );
        PlaceEntity overriddenPlace;
        TripPlanOverrideAction action;
        TripStopEntity removeTarget = null;
        if (suggestion.getSuggestionType() == AiSuggestionType.REMOVE_STOP) {
            removeTarget = findRemovableTarget(suggestion, stops);
            overriddenPlace = removeTarget.getPlace();
            action = TripPlanOverrideAction.REMOVE;
            orderedPlaceIds.remove(overriddenPlace.getId());
        } else {
            overriddenPlace = suggestion.getSuggestedPlace();
            if (overriddenPlace == null || orderedPlaceIds.contains(overriddenPlace.getId())) {
                throw new ApiException(HttpStatus.CONFLICT, "Suggested place is no longer available to add");
            }
            RouteSuggestionFit fit = routeSuggestionCalculator.fit(
                    trip,
                    stops,
                    overriddenPlace,
                    TripSuggestionContextService.ROUTE_RADIUS_METERS
            ).orElseThrow(() -> new ApiException(
                    HttpStatus.CONFLICT,
                    "Suggested place no longer fits the trip; generate suggestions again"
            ));
            orderedPlaceIds.add(fit.insertionPosition() - 1, overriddenPlace.getId());
            action = TripPlanOverrideAction.ADD;
        }

        suggestion.decide(AiSuggestionStatus.ACCEPTED, removeTarget, Instant.now());
        saveOverride(trip, overriddenPlace, action);
        suggestionRepository.deleteOtherSuggestions(
                tripId,
                AiSuggestionStatus.PENDING,
                suggestionId
        );
        TripEstimateResponse estimate = tripEstimateService.calculateInOrder(
                tripId,
                userId,
                sessionKey,
                orderedPlaceIds
        );
        if (suggestion.getSuggestionType() == AiSuggestionType.ADD_STOP
                && introducesScheduleConflict(stops, estimate)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Adding this place would exceed the trip budget or create a new opening-hours conflict"
            );
        }
        Map<UUID, TripStopEntity> recalculatedStops = stopsById(
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId)
        );
        return new TripSuggestionDecisionResponse(toResponse(suggestion, recalculatedStops), estimate);
    }

    private void ensureCurrentPlan(TripEntity trip, List<TripStopEntity> stops) {
        if (!planSelectionService.matchesStops(trip, stops)) {
            throw new ApiException(HttpStatus.CONFLICT, "Recalculate the trip before deciding suggestions");
        }
    }

    private TripStopEntity findRemovableTarget(AiSuggestionEntity suggestion, List<TripStopEntity> stops) {
        TripStopEntity target = findTargetStop(suggestion, stops);
        if (target.isMustVisit()) {
            throw new ApiException(HttpStatus.CONFLICT, "A must-visit stop cannot be removed");
        }
        return target;
    }

    private TripStopEntity findTargetStop(AiSuggestionEntity suggestion, List<TripStopEntity> stops) {
        UUID targetStopId = suggestion.getActiveTargetStopId();
        return stops.stream()
                .filter(stop -> stop.getId().equals(targetStopId))
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT,
                        "Suggested stop is no longer in the trip"
                ));
    }

    private void saveOverride(
            TripEntity trip,
            PlaceEntity place,
            TripPlanOverrideAction action
    ) {
        UUID id = UUID.randomUUID(); // Use random UUID as primary key
        overrideRepository.findByTripIdAndPlaceId(trip.getId(), place.getId()).ifPresentOrElse(
                existing -> existing.changeAction(action, Instant.now()),
                () -> overrideRepository.save(new TripPlanOverrideEntity(trip, place, action, Instant.now()))
        );
    }

    private boolean introducesScheduleConflict(List<TripStopEntity> previousStops, TripEstimateResponse estimate) {
        Set<UUID> previousConflicts = previousStops.stream()
                .filter(TripStopEntity::hasOpeningHoursConflict)
                .map(stop -> stop.getPlace().getId())
                .collect(Collectors.toSet());
        return estimate.overTime() || estimate.stops().stream()
                .anyMatch(stop -> stop.openingHoursConflict() && !previousConflicts.contains(stop.placeId()));
    }

    private Map<UUID, TripStopEntity> stopsById(List<TripStopEntity> stops) {
        Map<UUID, TripStopEntity> stopsById = new HashMap<>();
        stops.forEach(stop -> stopsById.put(stop.getId(), stop));
        return stopsById;
    }

    private AiSuggestionResponse toResponse(
            AiSuggestionEntity suggestion,
            Map<UUID, TripStopEntity> stopsById
    ) {
        UUID targetStopId = suggestion.getTargetStopId();
        TripStopEntity targetStop = targetStopId == null ? null : stopsById.get(targetStopId);
        PlaceEntity suggestedPlace = suggestion.getSuggestedPlace();
        return new AiSuggestionResponse(
                suggestion.getId(),
                suggestion.getSuggestionType(),
                targetStopId,
                targetStop == null ? suggestion.getTargetStopNameSnapshot() : targetStop.getPlaceNameSnapshot(),
                suggestedPlace == null ? null : suggestedPlace.getId(),
                suggestedPlace == null ? null : suggestedPlace.getName(),
                suggestion.getReason(),
                suggestion.getStatus(),
                suggestion.getCreatedAt(),
                suggestion.getDecidedAt()
        );
    }
}
