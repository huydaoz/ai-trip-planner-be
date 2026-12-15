package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripSuggestionPersistenceService {
    private final TripService tripService;
    private final TripStopRepository tripStopRepository;
    private final TripPlanSelectionService planSelectionService;
    private final PlaceRepository placeRepository;
    private final AiSuggestionRepository suggestionRepository;
    private final RouteSuggestionCalculator routeSuggestionCalculator;

    public TripSuggestionPersistenceService(
            TripService tripService,
            TripStopRepository tripStopRepository,
            TripPlanSelectionService planSelectionService,
            PlaceRepository placeRepository,
            AiSuggestionRepository suggestionRepository,
            RouteSuggestionCalculator routeSuggestionCalculator
    ) {
        this.tripService = tripService;
        this.tripStopRepository = tripStopRepository;
        this.planSelectionService = planSelectionService;
        this.placeRepository = placeRepository;
        this.suggestionRepository = suggestionRepository;
        this.routeSuggestionCalculator = routeSuggestionCalculator;
    }

    @Transactional
    public List<AiSuggestionResponse> save(
            UUID tripId,
            UUID userId,
            String sessionKey,
            TripSuggestionContext context,
            List<TripSuggestionDraft> drafts
    ) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        tripService.ensureEditable(trip);
        List<TripStopEntity> currentStops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId);
        List<UUID> currentStopIds = currentStops.stream().map(TripStopEntity::getId).toList();
        if (!currentStopIds.equals(context.stopIds())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Trip itinerary changed while suggestions were being generated; retry"
            );
        }
        if (!planSelectionService.matchesStops(trip, currentStops)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Trip selection changed while suggestions were being generated; retry"
            );
        }

        Map<UUID, TripStopEntity> stopsById = currentStops.stream()
                .collect(Collectors.toMap(TripStopEntity::getId, stop -> stop));
        Set<UUID> allowedRemovals = new HashSet<>(context.removableStopIds());
        Set<UUID> allowedAdditions = context.addCandidates().stream()
                .map(TripSuggestionPlace::placeId)
                .collect(Collectors.toSet());
        Set<UUID> requestedAdditionIds = drafts.stream()
                .filter(draft -> draft.suggestionType() == AiSuggestionType.ADD_STOP)
                .map(TripSuggestionDraft::suggestedPlaceId)
                .collect(Collectors.toSet());
        Map<UUID, PlaceEntity> placesById = new HashMap<>();
        placeRepository.findAllById(requestedAdditionIds)
                .forEach(place -> placesById.put(place.getId(), place));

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
        Set<String> seenTargets = new HashSet<>();
        Instant now = Instant.now();
        List<AiSuggestionEntity> entities = drafts.stream()
                .map(draft -> toEntity(
                        trip,
                        draft,
                        currentStops,
                        stopsById,
                        placesById,
                        allowedRemovals,
                        allowedAdditions,
                        pendingRemovalIds,
                        pendingAdditionIds,
                        seenTargets,
                        now
                ))
                .toList();
        List<AiSuggestionEntity> saved = suggestionRepository.saveAll(entities);
        return saved.stream().map(suggestion -> toResponse(suggestion, stopsById)).toList();
    }

    private AiSuggestionEntity toEntity(
            TripEntity trip,
            TripSuggestionDraft draft,
            List<TripStopEntity> currentStops,
            Map<UUID, TripStopEntity> stopsById,
            Map<UUID, PlaceEntity> placesById,
            Set<UUID> allowedRemovals,
            Set<UUID> allowedAdditions,
            Set<UUID> pendingRemovalIds,
            Set<UUID> pendingAdditionIds,
            Set<String> seenTargets,
            Instant now
    ) {
        if (draft.reason() == null || draft.reason().isBlank() || draft.reason().length() > 2000) {
            throw invalidSuggestions();
        }

        if (draft.suggestionType() == AiSuggestionType.REMOVE_STOP) {
            UUID targetStopId = draft.targetStopId();
            TripStopEntity targetStop = stopsById.get(targetStopId);
            if (targetStopId == null
                    || draft.suggestedPlaceId() != null
                    || targetStop == null
                    || targetStop.isMustVisit()
                    || !allowedRemovals.contains(targetStopId)
                    || pendingRemovalIds.contains(targetStopId)
                    || !seenTargets.add("REMOVE_STOP:" + targetStopId)) {
                throw invalidSuggestions();
            }
            return new AiSuggestionEntity(
                    trip,
                    AiSuggestionType.REMOVE_STOP,
                    targetStopId,
                    null,
                    draft.reason().trim(),
                    now
            );
        }

        UUID suggestedPlaceId = draft.suggestedPlaceId();
        PlaceEntity suggestedPlace = placesById.get(suggestedPlaceId);
        if (draft.suggestionType() != AiSuggestionType.ADD_STOP
                || draft.targetStopId() != null
                || suggestedPlaceId == null
                || suggestedPlace == null
                || !allowedAdditions.contains(suggestedPlaceId)) {
            throw invalidSuggestions();
        }
        if (pendingAdditionIds.contains(suggestedPlaceId)
                || !seenTargets.add("ADD_STOP:" + suggestedPlaceId)
                || routeSuggestionCalculator.fit(
                        trip,
                        currentStops,
                        suggestedPlace,
                        TripSuggestionContextService.ROUTE_RADIUS_METERS
                ).isEmpty()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Suggested place no longer fits the trip; generate suggestions again"
            );
        }
        return new AiSuggestionEntity(
                trip,
                AiSuggestionType.ADD_STOP,
                null,
                suggestedPlace,
                draft.reason().trim(),
                now
        );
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
                targetStop == null ? null : targetStop.getPlaceNameSnapshot(),
                suggestedPlace == null ? null : suggestedPlace.getId(),
                suggestedPlace == null ? null : suggestedPlace.getName(),
                suggestion.getReason(),
                suggestion.getStatus(),
                suggestion.getCreatedAt(),
                suggestion.getDecidedAt()
        );
    }

    private ApiException invalidSuggestions() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "AI returned invalid trip suggestions");
    }
}
