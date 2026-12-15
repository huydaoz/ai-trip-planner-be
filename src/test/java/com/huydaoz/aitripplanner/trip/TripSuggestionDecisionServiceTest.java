package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripSuggestionDecisionServiceTest {
    private TripService tripService;
    private TripPlanSelectionService planSelectionService;
    private TripPlanOverrideRepository overrideRepository;
    private TripStopRepository tripStopRepository;
    private AiSuggestionRepository suggestionRepository;
    private TripEstimateService tripEstimateService;
    private RouteSuggestionCalculator routeSuggestionCalculator;
    private TripSuggestionDecisionService decisionService;

    @BeforeEach
    void setUp() {
        tripService = mock(TripService.class);
        planSelectionService = mock(TripPlanSelectionService.class);
        overrideRepository = mock(TripPlanOverrideRepository.class);
        tripStopRepository = mock(TripStopRepository.class);
        suggestionRepository = mock(AiSuggestionRepository.class);
        tripEstimateService = mock(TripEstimateService.class);
        routeSuggestionCalculator = mock(RouteSuggestionCalculator.class);
        decisionService = new TripSuggestionDecisionService(
                tripService,
                planSelectionService,
                overrideRepository,
                tripStopRepository,
                suggestionRepository,
                tripEstimateService,
                routeSuggestionCalculator
        );
    }

    @Test
    void acceptingRemoveKeepsDecisionSnapshotAndAppliesOnlyTripOverride() {
        Fixture fixture = fixture(false);
        when(overrideRepository.findById(any())).thenReturn(Optional.empty());
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(fixture.tripId()))
                .thenReturn(List.of(fixture.stop()), List.of());
        TripEstimateResponse estimate = estimate(fixture.tripId());
        when(tripEstimateService.calculateInOrder(
                eq(fixture.tripId()),
                eq(null),
                eq(fixture.sessionKey()),
                eq(List.of())
        )).thenReturn(estimate);

        TripSuggestionDecisionResponse response = decisionService.decide(
                fixture.tripId(),
                fixture.suggestion().getId(),
                null,
                fixture.sessionKey(),
                new TripSuggestionDecisionRequest(TripSuggestionDecisionRequest.Decision.ACCEPT)
        );

        assertEquals(AiSuggestionStatus.ACCEPTED, response.suggestion().status());
        assertEquals(fixture.stop().getId(), response.suggestion().targetStopId());
        assertEquals("Optional stop", response.suggestion().targetStopName());
        assertEquals(fixture.stop().getId(), fixture.suggestion().getTargetStopId());
        assertNull(fixture.suggestion().getActiveTargetStopId());
        verify(overrideRepository).save(any(TripPlanOverrideEntity.class));
        verify(suggestionRepository).deleteOtherSuggestions(
                fixture.tripId(),
                AiSuggestionStatus.PENDING,
                fixture.suggestion().getId()
        );
        verify(tripEstimateService).calculateInOrder(
                fixture.tripId(), null, fixture.sessionKey(), List.of());
    }

    @Test
    void cannotAcceptRemovalOfMustVisitStop() {
        Fixture fixture = fixture(true);
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(fixture.tripId()))
                .thenReturn(List.of(fixture.stop()));

        assertThrows(ApiException.class, () -> decisionService.decide(
                fixture.tripId(),
                fixture.suggestion().getId(),
                null,
                fixture.sessionKey(),
                new TripSuggestionDecisionRequest(TripSuggestionDecisionRequest.Decision.ACCEPT)
        ));

        assertEquals(AiSuggestionStatus.PENDING, fixture.suggestion().getStatus());
        verify(overrideRepository, never()).save(any());
        verify(tripEstimateService, never()).calculateInOrder(
                any(UUID.class),
                nullable(UUID.class),
                anyString(),
                anyList()
        );
    }

    @Test
    void rejectingStaleRemovalPreservesTargetSnapshotWithoutRecalculating() {
        Fixture fixture = fixture(true);
        when(planSelectionService.matchesStops(fixture.trip(), List.of(fixture.stop()))).thenReturn(false);
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(fixture.tripId()))
                .thenReturn(List.of(fixture.stop()));

        TripSuggestionDecisionResponse response = decisionService.decide(
                fixture.tripId(),
                fixture.suggestion().getId(),
                null,
                fixture.sessionKey(),
                new TripSuggestionDecisionRequest(TripSuggestionDecisionRequest.Decision.REJECT)
        );

        assertEquals(AiSuggestionStatus.REJECTED, response.suggestion().status());
        assertEquals("Optional stop", response.suggestion().targetStopName());
        assertNull(response.estimate());
        verify(overrideRepository, never()).save(any());
        verify(tripEstimateService, never()).calculateInOrder(
                any(UUID.class),
                nullable(UUID.class),
                anyString(),
                anyList()
        );
    }

    @Test
    void acceptingAddUsesTheValidatedInsertionPositionAndRecalculates() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketEntity bucket = new TripBucketEntity(UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Add decision",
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
        PlaceEntity candidate = place("Suggested cafe", "21.028500", "105.865000");
        TripStopEntity firstStop = stop(trip, firstPlace, 1, now);
        TripStopEntity secondStop = stop(trip, secondPlace, 2, now);
        AiSuggestionEntity suggestion = new AiSuggestionEntity(
                trip,
                AiSuggestionType.ADD_STOP,
                null,
                candidate,
                "Fits between the two stops",
                now
        );
        when(tripService.getOwnedEntityForUpdate(trip.getId(), null, bucket.getSessionKey()))
                .thenReturn(trip);
        when(suggestionRepository.findByIdAndTrip_Id(suggestion.getId(), trip.getId()))
                .thenReturn(Optional.of(suggestion));
        when(planSelectionService.matchesStops(trip, List.of(firstStop, secondStop))).thenReturn(true);
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId()))
                .thenReturn(List.of(firstStop, secondStop), List.of());
        when(routeSuggestionCalculator.fit(
                trip,
                List.of(firstStop, secondStop),
                candidate,
                TripSuggestionContextService.ROUTE_RADIUS_METERS
        )).thenReturn(Optional.of(new RouteSuggestionFit(200, 40, 2)));
        when(overrideRepository.findById(any())).thenReturn(Optional.empty());
        TripEstimateResponse estimate = estimate(trip.getId());
        List<UUID> expectedOrder = List.of(firstPlace.getId(), candidate.getId(), secondPlace.getId());
        when(tripEstimateService.calculateInOrder(
                trip.getId(),
                null,
                bucket.getSessionKey(),
                expectedOrder
        )).thenReturn(estimate);

        TripSuggestionDecisionResponse response = decisionService.decide(
                trip.getId(),
                suggestion.getId(),
                null,
                bucket.getSessionKey(),
                new TripSuggestionDecisionRequest(TripSuggestionDecisionRequest.Decision.ACCEPT)
        );

        assertEquals(AiSuggestionStatus.ACCEPTED, response.suggestion().status());
        assertEquals(candidate.getId(), response.suggestion().suggestedPlaceId());
        verify(overrideRepository).save(any(TripPlanOverrideEntity.class));
        verify(tripEstimateService).calculateInOrder(
                trip.getId(), null, bucket.getSessionKey(), expectedOrder);
    }

    private Fixture fixture(boolean mustVisit) {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketEntity bucket = new TripBucketEntity(UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Decision test",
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
        PlaceEntity place = new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        "Optional stop",
                        PlaceCategory.CAFE,
                        null,
                        null,
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.860000"),
                        30,
                        null,
                        null,
                        null
                ),
                null,
                now
        );
        TripStopEntity stop = new TripStopEntity(
                trip,
                place,
                1,
                mustVisit,
                null,
                5,
                0,
                1000,
                trip.getStartDatetime().plusSeconds(300),
                trip.getStartDatetime().plusSeconds(2100),
                false,
                now
        );
        AiSuggestionEntity suggestion = new AiSuggestionEntity(
                trip,
                AiSuggestionType.REMOVE_STOP,
                stop.getId(),
                null,
                "Detour",
                now
        );
        when(tripService.getOwnedEntityForUpdate(trip.getId(), null, bucket.getSessionKey()))
                .thenReturn(trip);
        when(suggestionRepository.findByIdAndTrip_Id(suggestion.getId(), trip.getId()))
                .thenReturn(Optional.of(suggestion));
        when(planSelectionService.matchesStops(trip, List.of(stop))).thenReturn(true);
        return new Fixture(trip.getId(), bucket.getSessionKey(), trip, stop, suggestion);
    }

    private TripEstimateResponse estimate(UUID tripId) {
        return new TripEstimateResponse(tripId, List.of(), 0, 0, 0, 0, 0, 300, false, 0, List.of());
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
                        LocalTime.of(8, 0),
                        LocalTime.of(22, 0),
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
                trip.getStartDatetime().plusSeconds(position * 600L + 1800),
                false,
                now
        );
    }

    private record Fixture(
            UUID tripId,
            String sessionKey,
            TripEntity trip,
            TripStopEntity stop,
            AiSuggestionEntity suggestion
    ) {
    }
}
