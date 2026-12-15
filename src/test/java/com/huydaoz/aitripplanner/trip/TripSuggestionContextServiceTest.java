package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceRepository;
import com.huydaoz.aitripplanner.place.PlaceUpsertRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripSuggestionContextServiceTest {
    private TripService tripService;
    private TripPlanSelectionService planSelectionService;
    private TripStopRepository tripStopRepository;
    private PlaceRepository placeRepository;
    private AiSuggestionRepository suggestionRepository;
    private TripSuggestionContextService contextService;

    @BeforeEach
    void setUp() {
        tripService = org.mockito.Mockito.mock(TripService.class);
        planSelectionService = org.mockito.Mockito.mock(TripPlanSelectionService.class);
        tripStopRepository = org.mockito.Mockito.mock(TripStopRepository.class);
        placeRepository = org.mockito.Mockito.mock(PlaceRepository.class);
        suggestionRepository = org.mockito.Mockito.mock(AiSuggestionRepository.class);
        contextService = new TripSuggestionContextService(
                tripService,
                planSelectionService,
                tripStopRepository,
                placeRepository,
                suggestionRepository,
                new RouteSuggestionCalculator(
                        new HaversineTravelEstimator(),
                        new OpeningHoursScheduler()
                )
        );
    }

    @Test
    void excludesMustVisitStopsAndFiltersAddCandidatesByRouteAndBudget() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = trip(bucket, now);
        PlaceEntity mustPlace = place(
                "Must place",
                new BigDecimal("21.028500"),
                new BigDecimal("105.859200"),
                60,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );
        PlaceEntity optionalPlace = place(
                "Optional place",
                new BigDecimal("21.028500"),
                new BigDecimal("105.864200"),
                60,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );
        PlaceEntity candidate = place(
                "Nearby candidate",
                new BigDecimal("21.028500"),
                new BigDecimal("105.861700"),
                20,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );
        TripStopEntity mustStop = stop(trip, mustPlace, 1, true, now);
        TripStopEntity optionalStop = stop(trip, optionalPlace, 2, false, now);
        when(tripService.getOwnedEntity(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId))
                .thenReturn(List.of(mustStop, optionalStop));
        when(planSelectionService.matchesStops(trip, List.of(mustStop, optionalStop))).thenReturn(true);
        when(suggestionRepository.findAllByTrip_IdAndStatus(tripId, AiSuggestionStatus.PENDING))
                .thenReturn(List.of());
        when(placeRepository.findAllByLatitudeBetweenAndLongitudeBetween(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        )).thenReturn(List.of(candidate));

        TripSuggestionContext context = contextService.getContext(tripId, null, bucket.getSessionKey());

        assertEquals(List.of(optionalStop.getId()), context.removableStopIds());
        assertEquals(1, context.addCandidates().size());
        assertEquals(candidate.getId(), context.addCandidates().get(0).placeId());
        assertEquals(List.of(mustStop.getId(), optionalStop.getId()), context.stopIds());
    }

    private TripEntity trip(TripBucketEntity bucket, Instant now) {
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Suggestion context",
                        "Origin",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.854200"),
                        OffsetDateTime.of(2026, 12, 15, 8, 0, 0, 0, ZoneOffset.ofHours(7)),
                        300,
                        TransportMode.CAR,
                        TripPace.BALANCED
                ),
                now
        );
        trip.updateEstimate(2500, 120, now);
        return trip;
    }

    private TripStopEntity stop(
            TripEntity trip,
            PlaceEntity place,
            int position,
            boolean mustVisit,
            Instant now
    ) {
        return new TripStopEntity(
                trip,
                place,
                position,
                mustVisit,
                null,
                5,
                0,
                1000,
                trip.getStartDatetime().plusSeconds(position * 600L),
                trip.getStartDatetime().plusSeconds(position * 600L + 3600),
                false,
                now
        );
    }

    private PlaceEntity place(
            String name,
            BigDecimal latitude,
            BigDecimal longitude,
            int visitMinutes,
            LocalTime opens,
            LocalTime closes
    ) {
        return new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        name,
                        PlaceCategory.FOOD,
                        null,
                        null,
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        latitude,
                        longitude,
                        visitMinutes,
                        opens,
                        closes,
                        null
                ),
                null,
                Instant.now()
        );
    }
}
