package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TripAiSuggestionServiceTest {
    private TripSuggestionContextService contextService;
    private GeminiTripPlanningClient geminiTripPlanningClient;
    private TripSuggestionPersistenceService persistenceService;
    private TripAiSuggestionService suggestionService;

    @BeforeEach
    void setUp() {
        contextService = org.mockito.Mockito.mock(TripSuggestionContextService.class);
        geminiTripPlanningClient = org.mockito.Mockito.mock(GeminiTripPlanningClient.class);
        persistenceService = org.mockito.Mockito.mock(TripSuggestionPersistenceService.class);
        suggestionService = new TripAiSuggestionService(
                contextService,
                geminiTripPlanningClient,
                persistenceService
        );
    }

    @Test
    void rejectsMustVisitRemovalEvenIfTheModelReturnsIt() {
        UUID tripId = UUID.randomUUID();
        UUID optionalStopId = UUID.randomUUID();
        UUID mustVisitStopId = UUID.randomUUID();
        TripSuggestionContext context = context(
                List.of(stop(optionalStopId, false), stop(mustVisitStopId, true)),
                List.of(optionalStopId),
                List.of()
        );
        when(contextService.getContext(tripId, null, "session")).thenReturn(context);
        when(geminiTripPlanningClient.suggestChanges(context, 5)).thenReturn(List.of(
                new TripSuggestionDraft(
                        AiSuggestionType.REMOVE_STOP,
                        mustVisitStopId,
                        null,
                        "Must-visit stop"
                )
        ));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> suggestionService.generate(tripId, null, "session")
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        verify(persistenceService, never()).save(tripId, null, "session", context,
                List.of(new TripSuggestionDraft(
                        AiSuggestionType.REMOVE_STOP,
                        mustVisitStopId,
                        null,
                        "Must-visit stop"
                )));
    }

    @Test
    void persistsOnlySuggestionsForAllowedDatabaseCandidates() {
        UUID tripId = UUID.randomUUID();
        UUID stopId = UUID.randomUUID();
        UUID placeId = UUID.randomUUID();
        TripSuggestionContext context = context(
                List.of(stop(stopId, false)),
                List.of(stopId),
                List.of(new TripSuggestionPlace(
                        placeId,
                        "Nearby cafe",
                        PlaceCategory.CAFE,
                        40,
                        null,
                        null,
                        "Asia/Ho_Chi_Minh",
                        null,
                        300,
                        55,
                        2
                ))
        );
        List<TripSuggestionDraft> drafts = List.of(
                new TripSuggestionDraft(
                        AiSuggestionType.ADD_STOP,
                        null,
                        placeId,
                        "A nearby cafe fits the remaining time."
                )
        );
        List<AiSuggestionResponse> saved = List.of(new AiSuggestionResponse(
                UUID.randomUUID(),
                AiSuggestionType.ADD_STOP,
                null,
                null,
                placeId,
                "Nearby cafe",
                "A nearby cafe fits the remaining time.",
                AiSuggestionStatus.PENDING,
                Instant.parse("2026-12-15T00:00:00Z"),
                null
        ));
        when(contextService.getContext(tripId, null, "session")).thenReturn(context);
        when(geminiTripPlanningClient.suggestChanges(context, 5)).thenReturn(drafts);
        when(persistenceService.save(tripId, null, "session", context, drafts)).thenReturn(saved);

        assertEquals(saved, suggestionService.generate(tripId, null, "session"));
        verify(persistenceService).save(tripId, null, "session", context, drafts);
    }

    @Test
    void avoidsGeminiWhenThereAreNoEligibleSuggestionCandidates() {
        UUID tripId = UUID.randomUUID();
        TripSuggestionContext context = context(List.of(), List.of(), List.of());
        when(contextService.getContext(tripId, null, "session")).thenReturn(context);

        assertEquals(List.of(), suggestionService.generate(tripId, null, "session"));

        verify(geminiTripPlanningClient, never()).suggestChanges(context, 5);
        verify(persistenceService, never()).save(tripId, null, "session", context, List.of());
    }

    private TripSuggestionContext context(
            List<TripSuggestionStop> stops,
            List<UUID> removableStopIds,
            List<TripSuggestionPlace> addCandidates
    ) {
        return new TripSuggestionContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                120,
                0,
                false,
                TransportMode.CAR,
                TripPace.BALANCED,
                stops,
                removableStopIds,
                addCandidates,
                stops.stream().map(TripSuggestionStop::stopId).toList()
        );
    }

    private TripSuggestionStop stop(UUID stopId, boolean mustVisit) {
        return new TripSuggestionStop(
                stopId,
                UUID.randomUUID(),
                "Place",
                PlaceCategory.LANDMARK,
                1,
                mustVisit,
                60,
                10,
                0,
                1000,
                0,
                null,
                null,
                false
        );
    }
}
