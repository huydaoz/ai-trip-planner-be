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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripSuggestionPersistenceServiceTest {
    private TripService tripService;
    private TripStopRepository tripStopRepository;
    private TripPlanSelectionService planSelectionService;
    private PlaceRepository placeRepository;
    private AiSuggestionRepository suggestionRepository;
    private TripSuggestionPersistenceService persistenceService;

    @BeforeEach
    void setUp() {
        tripService = org.mockito.Mockito.mock(TripService.class);
        tripStopRepository = org.mockito.Mockito.mock(TripStopRepository.class);
        planSelectionService = org.mockito.Mockito.mock(TripPlanSelectionService.class);
        placeRepository = org.mockito.Mockito.mock(PlaceRepository.class);
        suggestionRepository = org.mockito.Mockito.mock(AiSuggestionRepository.class);
        persistenceService = new TripSuggestionPersistenceService(
                tripService,
                tripStopRepository,
                planSelectionService,
                placeRepository,
                suggestionRepository,
                new RouteSuggestionCalculator(
                        new HaversineTravelEstimator(),
                        new OpeningHoursScheduler()
                )
        );
    }

    @Test
    void persistsPendingAddAndRemoveSuggestionsWithResolvedNames() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        UUID tripId = UUID.randomUUID();
        UUID stopPlaceId = UUID.randomUUID();
        UUID suggestedPlaceId = UUID.randomUUID();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = trip(bucket, now);
        PlaceEntity stopPlace = place(stopPlaceId, "Optional stop", now);
        PlaceEntity suggestedPlace = place(suggestedPlaceId, "Suggested cafe", now);
        TripStopEntity stop = new TripStopEntity(
                trip,
                stopPlace,
                1,
                false,
                null,
                5,
                0,
                1000,
                trip.getStartDatetime().plusSeconds(300),
                trip.getStartDatetime().plusSeconds(3900),
                false,
                now
        );
        TripSuggestionContext context = new TripSuggestionContext(
                trip.getStartDatetime(),
                300,
                120,
                0,
                false,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(new TripSuggestionStop(
                        stop.getId(),
                        stopPlaceId,
                        "Optional stop",
                        PlaceCategory.LANDMARK,
                        1,
                        false,
                        60,
                        5,
                        0,
                        1000,
                        0,
                        stop.getPlannedStartAt(),
                        stop.getPlannedEndAt(),
                        false
                )),
                List.of(stop.getId()),
                List.of(new TripSuggestionPlace(
                        suggestedPlaceId,
                        "Suggested cafe",
                        PlaceCategory.CAFE,
                        30,
                        LocalTime.of(8, 0),
                        LocalTime.of(22, 0),
                        "Asia/Ho_Chi_Minh",
                        null,
                        300,
                        35,
                        1
                )),
                List.of(stop.getId())
        );
        List<TripSuggestionDraft> drafts = List.of(
                new TripSuggestionDraft(
                        AiSuggestionType.REMOVE_STOP,
                        stop.getId(),
                        null,
                        "The stop adds a detour."
                ),
                new TripSuggestionDraft(
                        AiSuggestionType.ADD_STOP,
                        null,
                        suggestedPlaceId,
                        "A cafe is close to the route."
                )
        );
        when(tripService.getOwnedEntityForUpdate(tripId, null, bucket.getSessionKey())).thenReturn(trip);
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(tripId)).thenReturn(List.of(stop));
        when(planSelectionService.matchesStops(trip, List.of(stop))).thenReturn(true);
        when(placeRepository.findAllById(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(suggestedPlace));
        when(suggestionRepository.findAllByTrip_IdAndStatus(tripId, AiSuggestionStatus.PENDING))
                .thenReturn(List.of());
        when(suggestionRepository.saveAll(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(invocation -> {
                    Iterable<AiSuggestionEntity> entities = invocation.getArgument(0);
                    List<AiSuggestionEntity> saved = new ArrayList<>();
                    entities.forEach(saved::add);
                    return saved;
                });

        List<AiSuggestionResponse> responses = persistenceService.save(
                tripId,
                null,
                bucket.getSessionKey(),
                context,
                drafts
        );

        assertEquals(2, responses.size());
        assertEquals(AiSuggestionStatus.PENDING, responses.get(0).status());
        assertEquals(stop.getId(), responses.get(0).targetStopId());
        assertEquals("Optional stop", responses.get(0).targetStopName());
        assertEquals(suggestedPlaceId, responses.get(1).suggestedPlaceId());
        assertEquals("Suggested cafe", responses.get(1).suggestedPlaceName());
    }

    private TripEntity trip(TripBucketEntity bucket, Instant now) {
        return new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Persistence",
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
    }

    private PlaceEntity place(UUID id, String name, Instant now) {
        return new PlaceEntity(
                id,
                new PlaceUpsertRequest(
                        name,
                        PlaceCategory.CAFE,
                        null,
                        null,
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.860000"),
                        30,
                        LocalTime.of(8, 0),
                        LocalTime.of(22, 0),
                        null
                ),
                null,
                now
        );
    }
}
