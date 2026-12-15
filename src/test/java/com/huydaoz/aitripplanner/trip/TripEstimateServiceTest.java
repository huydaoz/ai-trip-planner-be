package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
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

class TripEstimateServiceTest {
    private TripService tripService;
    private TripPlanSelectionService planSelectionService;
    private TripStopRepository tripStopRepository;
    private TripEstimateService estimateService;

    @BeforeEach
    void setUp() {
        tripService = mock(TripService.class);
        planSelectionService = mock(TripPlanSelectionService.class);
        tripStopRepository = mock(TripStopRepository.class);
        estimateService = new TripEstimateService(
                tripService,
                planSelectionService,
                tripStopRepository,
                new HaversineTravelEstimator(),
                new OpeningHoursScheduler()
        );
    }

    @Test
    void includesMustVisitStopAndSetsOverTimeFromBackendEstimate() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                tripId,
                bucket,
                null,
                bucket.getSessionKey(),
                tripRequest(60, new BigDecimal("21.028500"), new BigDecimal("105.854200")),
                now
        );
        PlaceEntity place = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                90,
                LocalTime.of(8, 0),
                LocalTime.of(10, 0)
        );
        when(tripService.getOwnedEntityForUpdate(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(planSelectionService.getSelections(trip))
                .thenReturn(List.of(new TripPlanPlaceSelection(place, true, "Must visit")));
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId)).thenReturn(List.of());

        TripEstimateResponse result =
                estimateService.calculate(tripId, null, bucket.getSessionKey());

        assertEquals(1, result.stops().size());
        assertTrue(result.stops().get(0).mustVisit());
        assertEquals("Must visit", result.stops().get(0).note());
        assertEquals(90, result.totalEstimatedMinutes());
        assertTrue(result.overTime());
        assertEquals(30, result.overTimeMinutes());
    }

    @Test
    void recalculatesStopsInTheValidatedAiOrder() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                tripId,
                bucket,
                null,
                bucket.getSessionKey(),
                tripRequest(600, new BigDecimal("21.028500"), new BigDecimal("105.854200")),
                now
        );
        PlaceEntity firstPlace = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                30,
                null,
                null
        );
        PlaceEntity secondPlace = place(
                new BigDecimal("21.038500"),
                new BigDecimal("105.864200"),
                45,
                null,
                null
        );
        when(tripService.getOwnedEntityForUpdate(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(planSelectionService.getSelections(trip)).thenReturn(List.of(
                new TripPlanPlaceSelection(firstPlace, false, null),
                new TripPlanPlaceSelection(secondPlace, true, "Must visit")
        ));
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId)).thenReturn(List.of());

        TripEstimateResponse result = estimateService.calculateInOrder(
                tripId,
                null,
                bucket.getSessionKey(),
                List.of(secondPlace.getId(), firstPlace.getId())
        );

        assertEquals(secondPlace.getId(), result.stops().get(0).placeId());
        assertEquals(1, result.stops().get(0).position());
        assertTrue(result.stops().get(0).mustVisit());
        assertEquals(firstPlace.getId(), result.stops().get(1).placeId());
        assertEquals(2, result.stops().get(1).position());
    }

    @Test
    void providesBackendTravelEstimatesWithoutExposingCoordinatesInTheContext() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                tripId,
                bucket,
                null,
                bucket.getSessionKey(),
                tripRequest(600, new BigDecimal("21.028500"), new BigDecimal("105.854200")),
                now
        );
        PlaceEntity firstPlace = place(
                new BigDecimal("21.038500"),
                new BigDecimal("105.864200"),
                30,
                null,
                null
        );
        PlaceEntity secondPlace = place(
                new BigDecimal("21.048500"),
                new BigDecimal("105.874200"),
                45,
                null,
                null
        );
        when(tripService.getOwnedEntity(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(planSelectionService.getSelections(trip)).thenReturn(List.of(
                new TripPlanPlaceSelection(firstPlace, false, "Private note"),
                new TripPlanPlaceSelection(secondPlace, true, null)
        ));

        TripOptimizationContext context =
                estimateService.getOptimizationContext(tripId, null, bucket.getSessionKey());

        assertEquals(2, context.stops().size());
        assertEquals(4, context.travelEstimates().size());
        assertEquals(2, context.travelEstimates().stream()
                .filter(TripOptimizationLeg::fromOrigin)
                .count());
        assertEquals(2, context.travelEstimates().stream()
                .filter(leg -> !leg.fromOrigin())
                .count());
    }

    @Test
    void appliesCustomVisitDurationWhenRecalculatingTheTimeline() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                tripId,
                bucket,
                null,
                bucket.getSessionKey(),
                tripRequest(600, new BigDecimal("21.028500"), new BigDecimal("105.854200")),
                now
        );
        PlaceEntity place = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                30,
                null,
                null
        );
        when(tripService.getOwnedEntityForUpdate(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(planSelectionService.getSelections(trip))
                .thenReturn(List.of(new TripPlanPlaceSelection(place, false, null)));
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId)).thenReturn(List.of());

        TripEstimateResponse result = estimateService.calculateInOrder(
                tripId,
                null,
                bucket.getSessionKey(),
                List.of(place.getId()),
                java.util.Map.of(place.getId(), 75)
        );

        assertEquals(75, result.totalVisitMinutes());
        assertEquals(75, result.stops().get(0).visitDurationMinutes());
        assertEquals(TripStatus.OPTIMIZED, trip.getStatus());
    }

    @Test
    void readsSavedItineraryWithoutRecalculatingOrChangingIt() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                tripId,
                bucket,
                null,
                bucket.getSessionKey(),
                tripRequest(180, new BigDecimal("21.028500"), new BigDecimal("105.854200")),
                now
        );
        trip.updateEstimate(2400, 90, now);
        PlaceEntity place = place(
                new BigDecimal("21.038500"),
                new BigDecimal("105.864200"),
                60,
                null,
                null
        );
        TripStopEntity stop = new TripStopEntity(
                trip,
                place,
                1,
                false,
                null,
                60,
                15,
                15,
                2400,
                trip.getStartDatetime().plusSeconds(900),
                trip.getStartDatetime().plusSeconds(4500),
                false,
                now
        );
        when(tripService.getOwnedEntity(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId)).thenReturn(List.of(stop));

        TripEstimateResponse result =
                estimateService.getCurrentEstimate(tripId, null, bucket.getSessionKey());

        assertEquals(2400, result.totalDistanceMeters());
        assertEquals(15, result.totalTravelMinutes());
        assertEquals(15, result.totalWaitingMinutes());
        assertEquals(60, result.totalVisitMinutes());
        assertEquals(90, result.totalEstimatedMinutes());
        assertEquals(stop.getId(), result.stops().get(0).id());
        assertEquals(TripStatus.OPTIMIZED, trip.getStatus());
        org.mockito.Mockito.verify(tripStopRepository, org.mockito.Mockito.never()).deleteAll(
                org.mockito.ArgumentMatchers.<TripStopEntity>anyList()
        );
    }

    private TripConstraintsRequest tripRequest(int budgetMinutes, BigDecimal latitude, BigDecimal longitude) {
        return new TripConstraintsRequest(
                "Test trip",
                "Origin",
                latitude,
                longitude,
                OffsetDateTime.of(2026, 12, 20, 8, 0, 0, 0, ZoneOffset.ofHours(7)),
                budgetMinutes,
                TransportMode.CAR,
                TripPace.BALANCED
        );
    }

    private PlaceEntity place(
            BigDecimal latitude,
            BigDecimal longitude,
            int visitMinutes,
            LocalTime opens,
            LocalTime closes
    ) {
        return new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        "Cafe",
                        PlaceCategory.CAFE,
                        null,
                        "Address",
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
