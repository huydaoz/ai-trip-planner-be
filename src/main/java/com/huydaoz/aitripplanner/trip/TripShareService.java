package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripShareService {
    private static final String SHARE_TOKEN_PATTERN = "[A-Za-z0-9_-]{43}";

    private final TripService tripService;
    private final TripRepository tripRepository;
    private final TripStopRepository tripStopRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public TripShareService(
            TripService tripService,
            TripRepository tripRepository,
            TripStopRepository tripStopRepository
    ) {
        this.tripService = tripService;
        this.tripRepository = tripRepository;
        this.tripStopRepository = tripStopRepository;
    }

    @Transactional
    public TripShareLinkResponse createShareLink(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        if (trip.getStatus() != TripStatus.FINALIZED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only finalized trips can be shared");
        }
        if (trip.getShareToken() == null) {
            trip.enableSharing(generateToken(), Instant.now());
            tripRepository.save(trip);
        }
        return new TripShareLinkResponse(trip.getShareToken());
    }

    @Transactional
    public void revokeShareLink(UUID tripId, UUID userId, String sessionKey) {
        TripEntity trip = tripService.getOwnedEntityForUpdate(tripId, userId, sessionKey);
        if (trip.getShareToken() != null) {
            trip.revokeSharing(Instant.now());
            tripRepository.save(trip);
        }
    }

    @Transactional(readOnly = true)
    public SharedTripResponse getSharedTrip(String token) {
        if (token == null || !token.matches(SHARE_TOKEN_PATTERN)) {
            throw notFound();
        }
        TripEntity trip = tripRepository.findByShareToken(token)
                .filter(candidate -> candidate.getStatus() == TripStatus.FINALIZED)
                .orElseThrow(TripShareService::notFound);
        List<TripStopEntity> stops =
                tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId());

        int totalTravelMinutes = 0;
        int totalWaitingMinutes = 0;
        int totalVisitMinutes = 0;
        List<String> openingHoursConflicts = new ArrayList<>();
        List<SharedTripResponse.SharedTripStop> sharedStops = new ArrayList<>();
        for (TripStopEntity stop : stops) {
            totalTravelMinutes += stop.getTravelDurationMinutes();
            totalWaitingMinutes += stop.getWaitingMinutes();
            totalVisitMinutes += stop.getVisitDurationMinutes();
            if (stop.hasOpeningHoursConflict()) {
                openingHoursConflicts.add(
                        stop.getPlaceNameSnapshot() + ": visit duration does not fit its opening hours");
            }
            sharedStops.add(new SharedTripResponse.SharedTripStop(
                    stop.getPlaceNameSnapshot(),
                    stop.getPlace().getCategory(),
                    stop.getAddressSnapshot(),
                    stop.getLatitudeSnapshot(),
                    stop.getLongitudeSnapshot(),
                    stop.getPosition(),
                    stop.isMustVisit(),
                    stop.getDistanceFromPreviousMeters(),
                    stop.getTravelDurationMinutes(),
                    stop.getWaitingMinutes(),
                    stop.getVisitDurationMinutes(),
                    stop.getPlannedStartAt(),
                    stop.getPlannedEndAt(),
                    stop.hasOpeningHoursConflict()
            ));
        }

        return new SharedTripResponse(
                new SharedTripResponse.SharedTripDetails(
                        trip.getName(),
                        trip.getOriginName(),
                        trip.getOriginLatitude(),
                        trip.getOriginLongitude(),
                        trip.getStartDatetime(),
                        trip.getBudgetMinutes(),
                        trip.getTransportMode(),
                        trip.getStatus(),
                        trip.isOverTime(),
                        trip.getOverTimeMinutes(),
                        trip.getTotalDistanceMeters(),
                        trip.getTotalEstimatedMinutes()
                ),
                new SharedTripResponse.SharedTripItinerary(
                        List.copyOf(sharedStops),
                        trip.getTotalDistanceMeters(),
                        totalTravelMinutes,
                        totalWaitingMinutes,
                        totalVisitMinutes,
                        trip.getTotalEstimatedMinutes(),
                        trip.getBudgetMinutes(),
                        trip.isOverTime(),
                        trip.getOverTimeMinutes(),
                        List.copyOf(openingHoursConflicts)
                )
        );
    }

    private String generateToken() {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Shared trip not found");
    }
}
