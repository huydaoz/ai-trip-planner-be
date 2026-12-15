package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceUpsertRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripItineraryServiceTest {
    private TripService tripService;
    private TripStopRepository tripStopRepository;
    private TripPlanSelectionService planSelectionService;
    private TripEstimateService tripEstimateService;
    private TripItineraryService itineraryService;

    @BeforeEach
    void setUp() {
        tripService = mock(TripService.class);
        tripStopRepository = mock(TripStopRepository.class);
        planSelectionService = mock(TripPlanSelectionService.class);
        tripEstimateService = mock(TripEstimateService.class);
        itineraryService = new TripItineraryService(
                tripService,
                tripStopRepository,
                planSelectionService,
                tripEstimateService
        );
    }

    @Test
    void reordersAllStopsAndAppliesPerStopDurations() {
        Fixture fixture = fixture();
        TripStopUpdateRequest request = new TripStopUpdateRequest(List.of(
                new TripStopUpdateRequest.StopUpdate(fixture.secondStop().getId(), 75),
                new TripStopUpdateRequest.StopUpdate(fixture.firstStop().getId(), 120)
        ));
        TripEstimateResponse estimate = estimate(fixture.trip().getId());
        when(tripService.getOwnedEntityForUpdate(fixture.trip().getId(), null, fixture.sessionKey()))
                .thenReturn(fixture.trip());
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(fixture.trip().getId()))
                .thenReturn(List.of(fixture.firstStop(), fixture.secondStop()));
        when(planSelectionService.matchesStops(
                fixture.trip(),
                List.of(fixture.firstStop(), fixture.secondStop())
        )).thenReturn(true);
        when(tripEstimateService.calculateInOrder(
                fixture.trip().getId(),
                null,
                fixture.sessionKey(),
                List.of(fixture.secondStop().getPlace().getId(), fixture.firstStop().getPlace().getId()),
                Map.of(fixture.secondStop().getPlace().getId(), 75, fixture.firstStop().getPlace().getId(), 120)
        )).thenReturn(estimate);

        assertEquals(estimate, itineraryService.updateStops(
                fixture.trip().getId(), null, fixture.sessionKey(), request));
    }

    @Test
    void refusesAStopListThatOmitsAnExistingStop() {
        Fixture fixture = fixture();
        when(tripService.getOwnedEntityForUpdate(fixture.trip().getId(), null, fixture.sessionKey()))
                .thenReturn(fixture.trip());
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(fixture.trip().getId()))
                .thenReturn(List.of(fixture.firstStop(), fixture.secondStop()));
        when(planSelectionService.matchesStops(
                fixture.trip(),
                List.of(fixture.firstStop(), fixture.secondStop())
        )).thenReturn(true);

        assertThrows(ApiException.class, () -> itineraryService.updateStops(
                fixture.trip().getId(),
                null,
                fixture.sessionKey(),
                new TripStopUpdateRequest(List.of(
                        new TripStopUpdateRequest.StopUpdate(fixture.firstStop().getId(), 60)
                ))
        ));

        verify(tripEstimateService, never()).calculateInOrder(
                fixture.trip().getId(),
                null,
                fixture.sessionKey(),
                List.of(),
                Map.of()
        );
    }

    @Test
    void finalizesAnOptimizedTripEvenWhenItHasExplicitlyAcceptedWarnings() {
        Fixture fixture = fixture();
        fixture.trip().updateEstimate(100_000, fixture.trip().getBudgetMinutes() + 30, Instant.now());
        when(tripService.getOwnedEntityForUpdate(fixture.trip().getId(), null, fixture.sessionKey()))
                .thenReturn(fixture.trip());
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(fixture.trip().getId()))
                .thenReturn(List.of(fixture.firstStop(), fixture.secondStop()));
        when(planSelectionService.matchesStops(
                fixture.trip(),
                List.of(fixture.firstStop(), fixture.secondStop())
        )).thenReturn(true);

        itineraryService.finalizeTrip(fixture.trip().getId(), null, fixture.sessionKey());

        assertEquals(TripStatus.FINALIZED, fixture.trip().getStatus());
        assertEquals(true, fixture.trip().isOverTime());
    }

    private Fixture fixture() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketEntity bucket = new TripBucketEntity(UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Manual itinerary",
                        "Origin",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.854200"),
                        OffsetDateTime.parse("2026-12-15T08:00:00+07:00"),
                        300,
                        TransportMode.CAR,
                        TripPace.BALANCED
                ),
                now
        );
        PlaceEntity firstPlace = place("First stop", "21.028500", "105.860000");
        PlaceEntity secondPlace = place("Second stop", "21.028500", "105.870000");
        TripStopEntity firstStop = stop(trip, firstPlace, 1, now);
        TripStopEntity secondStop = stop(trip, secondPlace, 2, now);
        return new Fixture(trip, bucket.getSessionKey(), firstStop, secondStop);
    }

    private PlaceEntity place(String name, String latitude, String longitude) {
        return new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        name,
                        PlaceCategory.CAFE,
                        null,
                        null,
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        new BigDecimal(latitude),
                        new BigDecimal(longitude),
                        30,
                        null,
                        null,
                        null
                ),
                null,
                Instant.now()
        );
    }

    private TripStopEntity stop(TripEntity trip, PlaceEntity place, int position, Instant now) {
        return new TripStopEntity(
                trip,
                place,
                position,
                false,
                null,
                5,
                0,
                1000,
                trip.getStartDatetime().plusSeconds(position * 600L),
                trip.getStartDatetime().plusSeconds(position * 2400L),
                false,
                now
        );
    }

    private TripEstimateResponse estimate(UUID tripId) {
        return new TripEstimateResponse(tripId, List.of(), 0, 0, 0, 0, 0, 300, false, 0, List.of());
    }

    private record Fixture(
            TripEntity trip,
            String sessionKey,
            TripStopEntity firstStop,
            TripStopEntity secondStop
    ) {
    }
}
