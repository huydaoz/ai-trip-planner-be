package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import java.time.Instant;
import java.util.ArrayList;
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
public class TripEstimateService {
    private final TripService tripService;
    private final TripPlanSelectionService planSelectionService;
    private final TripStopRepository tripStopRepository;
    private final HaversineTravelEstimator travelEstimator;
    private final OpeningHoursScheduler openingHoursScheduler;

    public TripEstimateService(
            TripService tripService,
            TripPlanSelectionService planSelectionService,
            TripStopRepository tripStopRepository,
            HaversineTravelEstimator travelEstimator,
            OpeningHoursScheduler openingHoursScheduler
    ) {
        this.tripService = tripService;
        this.planSelectionService = planSelectionService;
        this.tripStopRepository = tripStopRepository;
        this.travelEstimator = travelEstimator;
        this.openingHoursScheduler = openingHoursScheduler;
    }

    @Transactional
    public TripEstimateResponse calculate(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        tripService.ensureEditable(trip);
        List<TripPlanPlaceSelection> selections = planSelectionService.getSelections(trip);
        List<TripStopEntity> existingStops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId());
        Map<UUID, TripPlanPlaceSelection> selectionsByPlaceId = selections.stream()
                .collect(java.util.stream.Collectors.toMap(
                        selection -> selection.place().getId(),
                        selection -> selection
                ));
        Set<UUID> currentStopPlaceIds = existingStops.stream()
                .map(stop -> stop.getPlace().getId())
                .collect(java.util.stream.Collectors.toSet());
        if (currentStopPlaceIds.equals(selectionsByPlaceId.keySet())) {
            selections = existingStops.stream()
                    .map(stop -> selectionsByPlaceId.get(stop.getPlace().getId()))
                    .toList();
        }
        Map<UUID, Integer> visitDurations = existingStops.stream()
                .collect(java.util.stream.Collectors.toMap(
                        stop -> stop.getPlace().getId(),
                        TripStopEntity::getVisitDurationMinutes
                ));
        return calculate(trip, selections, visitDurations);
    }

    @Transactional(readOnly = true)
    public TripEstimateResponse getCurrentEstimate(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntity(tripId, userId, sessionKey);
        List<TripStopEntity> stops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId());
        int totalTravelMinutes = 0;
        int totalWaitingMinutes = 0;
        int totalVisitMinutes = 0;
        List<String> openingHoursConflicts = new ArrayList<>();
        for (TripStopEntity stop : stops) {
            totalTravelMinutes = addSupported(
                    totalTravelMinutes, stop.getTravelDurationMinutes(), "travel time");
            totalWaitingMinutes = addSupported(
                    totalWaitingMinutes, stop.getWaitingMinutes(), "waiting time");
            totalVisitMinutes = addSupported(
                    totalVisitMinutes, stop.getVisitDurationMinutes(), "visit time");
            if (stop.hasOpeningHoursConflict()) {
                openingHoursConflicts.add(
                        stop.getPlaceNameSnapshot() + ": visit duration does not fit its opening hours");
            }
        }
        return new TripEstimateResponse(
                trip.getId(),
                stops.stream().map(this::toResponse).toList(),
                trip.getTotalDistanceMeters(),
                totalTravelMinutes,
                totalWaitingMinutes,
                totalVisitMinutes,
                trip.getTotalEstimatedMinutes(),
                trip.getBudgetMinutes(),
                trip.isOverTime(),
                trip.getOverTimeMinutes(),
                List.copyOf(openingHoursConflicts)
        );
    }

    @Transactional(readOnly = true)
    public TripOptimizationContext getOptimizationContext(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntity(tripId, userId, sessionKey);
        tripService.ensureEditable(trip);
        List<TripPlanPlaceSelection> selections = planSelectionService.getSelections(trip);
        List<TripStopEntity> existingStops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId());
        Map<UUID, Integer> currentVisitDurations = planSelectionService.matchesStops(trip, existingStops)
                ? existingStops.stream().collect(java.util.stream.Collectors.toMap(
                        stop -> stop.getPlace().getId(),
                        TripStopEntity::getVisitDurationMinutes
                ))
                : Map.of();
        List<TripOptimizationStop> stops = selections.stream()
                .map(selection -> {
                    PlaceEntity place = selection.place();
                    return new TripOptimizationStop(
                            place.getId(),
                            place.getName(),
                            place.getCategory(),
                            currentVisitDurations.getOrDefault(
                                    place.getId(),
                                    place.getAverageVisitMinutes()
                            ),
                            place.getOpenTime(),
                            place.getCloseTime(),
                            place.getTimezoneId(),
                            selection.mustVisit()
                    );
                })
                .toList();
        List<TripOptimizationLeg> travelEstimates = new ArrayList<>();
        for (TripPlanPlaceSelection toSelection : selections) {
            PlaceEntity toPlace = toSelection.place();
            TravelEstimate fromOrigin = travelEstimator.estimate(
                    trip.getOriginLatitude(),
                    trip.getOriginLongitude(),
                    toPlace.getLatitude(),
                    toPlace.getLongitude(),
                    trip.getTransportMode()
            );
            travelEstimates.add(new TripOptimizationLeg(
                    null,
                    toPlace.getId(),
                    true,
                    fromOrigin.distanceMeters(),
                    fromOrigin.durationMinutes()
            ));

            for (TripPlanPlaceSelection fromSelection : selections) {
                PlaceEntity fromPlace = fromSelection.place();
                if (fromPlace.getId().equals(toPlace.getId())) {
                    continue;
                }
                TravelEstimate betweenPlaces = travelEstimator.estimate(
                        fromPlace.getLatitude(),
                        fromPlace.getLongitude(),
                        toPlace.getLatitude(),
                        toPlace.getLongitude(),
                        trip.getTransportMode()
                );
                travelEstimates.add(new TripOptimizationLeg(
                        fromPlace.getId(),
                        toPlace.getId(),
                        false,
                        betweenPlaces.distanceMeters(),
                        betweenPlaces.durationMinutes()
                ));
            }
        }
        return new TripOptimizationContext(
                trip.getStartDatetime(),
                trip.getBudgetMinutes(),
                trip.getTransportMode(),
                trip.getPace(),
                stops,
                travelEstimates
        );
    }

    @Transactional
    public TripEstimateResponse calculateInOrder(
            UUID tripId,
            UUID userId,
            String sessionKey,
            List<UUID> orderedPlaceIds
    ) {
        return calculateInOrder(tripId, userId, sessionKey, orderedPlaceIds, Map.of());
    }

    @Transactional
    public TripEstimateResponse calculateInOrder(
            UUID tripId,
            UUID userId,
            String sessionKey,
            List<UUID> orderedPlaceIds,
            Map<UUID, Integer> visitDurations
    ) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        tripService.ensureEditable(trip);
        List<TripPlanPlaceSelection> selections = planSelectionService.getSelections(trip);
        Map<UUID, TripPlanPlaceSelection> itemsByPlaceId = new HashMap<>();
        selections.forEach(selection -> itemsByPlaceId.put(selection.place().getId(), selection));

        Set<UUID> requestedPlaceIds = new HashSet<>(orderedPlaceIds);
        if (requestedPlaceIds.size() != orderedPlaceIds.size()
                || !requestedPlaceIds.equals(itemsByPlaceId.keySet())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Trip plan changed while optimization was running; retry"
            );
        }

        Map<UUID, Integer> effectiveVisitDurations = tripStopRepository
                .findAllByTrip_IdOrderByPositionAsc(trip.getId())
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        stop -> stop.getPlace().getId(),
                        TripStopEntity::getVisitDurationMinutes
                ));
        effectiveVisitDurations.putAll(visitDurations);
        if (effectiveVisitDurations.entrySet().stream().anyMatch(entry ->
                !itemsByPlaceId.containsKey(entry.getKey())
                        || entry.getValue() == null
                        || entry.getValue() <= 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Visit durations must be positive for selected stops");
        }
        List<TripPlanPlaceSelection> orderedItems = orderedPlaceIds.stream()
                .map(itemsByPlaceId::get)
                .toList();
        return calculate(trip, orderedItems, effectiveVisitDurations);
    }

    private TripEstimateResponse calculate(
            TripEntity trip,
            List<TripPlanPlaceSelection> selections,
            Map<UUID, Integer> visitDurations
    ) {
        List<TripStopEntity> existingStops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId());
        tripStopRepository.deleteAll(existingStops);
        tripStopRepository.flush();

        List<TripStopEntity> stops = new ArrayList<>(selections.size());
        List<String> openingHoursConflicts = new ArrayList<>();
        Instant nextDeparture = trip.getStartDatetime();
        var previousLatitude = trip.getOriginLatitude();
        var previousLongitude = trip.getOriginLongitude();
        int totalDistanceMeters = 0;
        int totalTravelMinutes = 0;
        int totalWaitingMinutes = 0;
        int totalVisitMinutes = 0;

        for (int index = 0; index < selections.size(); index++) {
            TripPlanPlaceSelection selection = selections.get(index);
            PlaceEntity place = selection.place();
            int visitDurationMinutes = visitDurations.getOrDefault(
                    place.getId(),
                    place.getAverageVisitMinutes()
            );
            TravelEstimate travel = travelEstimator.estimate(
                    previousLatitude,
                    previousLongitude,
                    place.getLatitude(),
                    place.getLongitude(),
                    trip.getTransportMode()
            );
            Instant arrival = nextDeparture.plusSeconds((long) travel.durationMinutes() * 60);
            OpeningHoursSchedule schedule = openingHoursScheduler.schedule(
                    arrival,
                    visitDurationMinutes,
                    place.getOpenTime(),
                    place.getCloseTime(),
                    place.getTimezoneId()
            );

            totalDistanceMeters = addSupported(
                    totalDistanceMeters, travel.distanceMeters(), "distance");
            totalTravelMinutes = addSupported(
                    totalTravelMinutes, travel.durationMinutes(), "travel time");
            totalWaitingMinutes = addSupported(
                    totalWaitingMinutes, schedule.waitingMinutes(), "waiting time");
            totalVisitMinutes = addSupported(
                    totalVisitMinutes, visitDurationMinutes, "visit time");
            if (schedule.conflict()) {
                openingHoursConflicts.add(
                        place.getName() + ": visit duration does not fit its opening hours");
            }

            stops.add(new TripStopEntity(
                    trip,
                    place,
                    index + 1,
                    selection.mustVisit(),
                    selection.note(),
                    visitDurationMinutes,
                    travel.durationMinutes(),
                    schedule.waitingMinutes(),
                    travel.distanceMeters(),
                    schedule.plannedStart(),
                    schedule.plannedEnd(),
                    schedule.conflict(),
                    Instant.now()
            ));

            nextDeparture = schedule.departureForNextStop();
            previousLatitude = place.getLatitude();
            previousLongitude = place.getLongitude();
        }

        int totalEstimatedMinutes = addSupported(
                addSupported(totalTravelMinutes, totalWaitingMinutes, "total duration"),
                totalVisitMinutes,
                "total duration"
        );
        trip.updateEstimate(totalDistanceMeters, totalEstimatedMinutes, Instant.now());
        tripStopRepository.saveAll(stops);

        return new TripEstimateResponse(
                trip.getId(),
                stops.stream().map(this::toResponse).toList(),
                totalDistanceMeters,
                totalTravelMinutes,
                totalWaitingMinutes,
                totalVisitMinutes,
                totalEstimatedMinutes,
                trip.getBudgetMinutes(),
                trip.isOverTime(),
                trip.getOverTimeMinutes(),
                List.copyOf(openingHoursConflicts)
        );
    }

    private int addSupported(int left, int right, String valueName) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException exception) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Calculated " + valueName + " exceeds the supported range"
            );
        }
    }

    private TripStopResponse toResponse(TripStopEntity stop) {
        PlaceEntity place = stop.getPlace();
        return new TripStopResponse(
                stop.getId(),
                place.getId(),
                stop.getPlaceNameSnapshot(),
                place.getCategory(),
                stop.getAddressSnapshot(),
                stop.getLatitudeSnapshot(),
                stop.getLongitudeSnapshot(),
                stop.getPosition(),
                stop.isMustVisit(),
                stop.getNote(),
                stop.getDistanceFromPreviousMeters(),
                stop.getTravelDurationMinutes(),
                stop.getWaitingMinutes(),
                stop.getVisitDurationMinutes(),
                stop.getPlannedStartAt(),
                stop.getPlannedEndAt(),
                stop.hasOpeningHoursConflict()
        );
    }
}
