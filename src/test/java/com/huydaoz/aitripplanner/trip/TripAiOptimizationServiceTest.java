package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TripAiOptimizationServiceTest {
    private TripEstimateService tripEstimateService;
    private GeminiTripPlanningClient geminiTripPlanningClient;
    private TripAiOptimizationService optimizationService;

    @BeforeEach
    void setUp() {
        tripEstimateService = org.mockito.Mockito.mock(TripEstimateService.class);
        geminiTripPlanningClient = org.mockito.Mockito.mock(GeminiTripPlanningClient.class);
        optimizationService = new TripAiOptimizationService(tripEstimateService, geminiTripPlanningClient);
    }

    @Test
    void rejectsAnIncompleteAiOrderBeforeRecalculatingTheTrip() {
        UUID tripId = UUID.randomUUID();
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        TripOptimizationContext context = new TripOptimizationContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(stop(firstId), stop(secondId)),
                List.of()
        );
        when(tripEstimateService.getOptimizationContext(tripId, null, "session"))
                .thenReturn(context);
        when(geminiTripPlanningClient.orderStops(context)).thenReturn(List.of(firstId));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> optimizationService.optimize(tripId, null, "session")
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        verify(tripEstimateService, never()).calculateInOrder(
                org.mockito.ArgumentMatchers.eq(tripId),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq("session"),
                org.mockito.ArgumentMatchers.anyList()
        );
    }

    @Test
    void skipsGeminiWhenThereAreNoSelectedStops() {
        UUID tripId = UUID.randomUUID();
        TripOptimizationContext context = new TripOptimizationContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(),
                List.of()
        );
        when(tripEstimateService.getOptimizationContext(tripId, null, "session"))
                .thenReturn(context);

        optimizationService.optimize(tripId, null, "session");

        verify(geminiTripPlanningClient, never()).orderStops(context);
        verify(tripEstimateService).calculateInOrder(tripId, null, "session", List.of());
    }

    private TripOptimizationStop stop(UUID placeId) {
        return new TripOptimizationStop(
                placeId,
                "Cafe",
                com.huydaoz.aitripplanner.place.PlaceCategory.CAFE,
                45,
                null,
                null,
                "Asia/Ho_Chi_Minh",
                false
        );
    }
}
