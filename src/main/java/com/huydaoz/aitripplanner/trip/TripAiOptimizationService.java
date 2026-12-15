package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TripAiOptimizationService {
    private final TripEstimateService tripEstimateService;
    private final GeminiTripPlanningClient geminiTripPlanningClient;

    public TripAiOptimizationService(
            TripEstimateService tripEstimateService,
            GeminiTripPlanningClient geminiTripPlanningClient
    ) {
        this.tripEstimateService = tripEstimateService;
        this.geminiTripPlanningClient = geminiTripPlanningClient;
    }

    public TripEstimateResponse optimize(UUID tripId, UUID userId, String sessionKey) {
        TripOptimizationContext context =
                tripEstimateService.getOptimizationContext(tripId, userId, sessionKey);
        List<UUID> originalOrder = context.stops().stream()
                .map(TripOptimizationStop::placeId)
                .toList();
        if (originalOrder.isEmpty()) {
            return tripEstimateService.calculateInOrder(tripId, userId, sessionKey, originalOrder);
        }

        List<UUID> optimizedOrder = geminiTripPlanningClient.orderStops(context);
        validateOrder(originalOrder, optimizedOrder);
        return tripEstimateService.calculateInOrder(tripId, userId, sessionKey, optimizedOrder);
    }

    private void validateOrder(List<UUID> originalOrder, List<UUID> optimizedOrder) {
        Set<UUID> expected = new HashSet<>(originalOrder);
        Set<UUID> actual = new HashSet<>(optimizedOrder);
        if (optimizedOrder.size() != originalOrder.size()
                || actual.size() != optimizedOrder.size()
                || !actual.equals(expected)) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI returned an incomplete or invalid stop order");
        }
    }
}
