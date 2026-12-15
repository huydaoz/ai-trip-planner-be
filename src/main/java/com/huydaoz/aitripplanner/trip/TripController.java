package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiResponse;
import com.huydaoz.aitripplanner.auth.AppUserDetails;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/trips")
@Tag(name = "Trips", description = "Create, optimize, edit, and finalize itineraries")
@SecurityRequirements({
        @SecurityRequirement(name = "Bearer Authentication"),
        @SecurityRequirement(name = "Guest Session Key")
})
public class TripController {
    private final TripService tripService;
    private final TripEstimateService tripEstimateService;
    private final TripAiOptimizationService tripAiOptimizationService;
    private final TripAiSuggestionService tripAiSuggestionService;
    private final TripSuggestionDecisionService tripSuggestionDecisionService;
    private final TripItineraryService tripItineraryService;

    public TripController(
            TripService tripService,
            TripEstimateService tripEstimateService,
            TripAiOptimizationService tripAiOptimizationService,
            TripAiSuggestionService tripAiSuggestionService,
            TripSuggestionDecisionService tripSuggestionDecisionService,
            TripItineraryService tripItineraryService
    ) {
        this.tripService = tripService;
        this.tripEstimateService = tripEstimateService;
        this.tripAiOptimizationService = tripAiOptimizationService;
        this.tripAiSuggestionService = tripAiSuggestionService;
        this.tripSuggestionDecisionService = tripSuggestionDecisionService;
        this.tripItineraryService = tripItineraryService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TripResponse>>> list(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trips",
                tripService.list(userId(user), sessionKey)
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TripResponse>> create(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @Valid @RequestBody TripConstraintsRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Trip draft created",
                tripService.create(userId(user), sessionKey, request)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TripResponse>> get(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip",
                tripService.get(id, userId(user), sessionKey)
        ));
    }

    @PutMapping("/{id}/constraints")
    public ResponseEntity<ApiResponse<TripResponse>> updateConstraints(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @Valid @RequestBody TripConstraintsRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip constraints updated",
                tripService.updateConstraints(id, userId(user), sessionKey, request)
        ));
    }

    @PostMapping("/{id}/calculate")
    public ResponseEntity<ApiResponse<TripEstimateResponse>> calculate(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip estimate recalculated",
                tripEstimateService.calculate(id, userId(user), sessionKey)
        ));
    }

    @GetMapping("/{id}/itinerary")
    public ResponseEntity<ApiResponse<TripEstimateResponse>> getItinerary(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Current trip itinerary",
                tripEstimateService.getCurrentEstimate(id, userId(user), sessionKey)
        ));
    }

    @PutMapping("/{id}/stops")
    public ResponseEntity<ApiResponse<TripEstimateResponse>> updateStops(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @Valid @RequestBody TripStopUpdateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip stops updated and recalculated",
                tripItineraryService.updateStops(id, userId(user), sessionKey, request)
        ));
    }

    @PostMapping("/{id}/finalize")
    public ResponseEntity<ApiResponse<TripResponse>> finalizeTrip(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip finalized",
                tripItineraryService.finalizeTrip(id, userId(user), sessionKey)
        ));
    }

    @PostMapping("/{id}/optimize")
    public ResponseEntity<ApiResponse<TripEstimateResponse>> optimize(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip AI-optimized and recalculated",
                tripAiOptimizationService.optimize(id, userId(user), sessionKey)
        ));
    }

    @PostMapping("/{id}/suggestions")
    public ResponseEntity<ApiResponse<List<AiSuggestionResponse>>> generateSuggestions(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "AI suggestions generated",
                tripAiSuggestionService.generate(id, userId(user), sessionKey)
        ));
    }

    @GetMapping("/{id}/suggestions")
    public ResponseEntity<ApiResponse<List<AiSuggestionResponse>>> listSuggestions(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip suggestions",
                tripSuggestionDecisionService.list(id, userId(user), sessionKey)
        ));
    }

    @PostMapping("/{id}/suggestions/{suggestionId}/decision")
    public ResponseEntity<ApiResponse<TripSuggestionDecisionResponse>> decideSuggestion(
            @PathVariable UUID id,
            @PathVariable UUID suggestionId,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @Valid @RequestBody TripSuggestionDecisionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip suggestion decision recorded",
                tripSuggestionDecisionService.decide(
                        id,
                        suggestionId,
                        userId(user),
                        sessionKey,
                        request
                )
        ));
    }

    private UUID userId(AppUserDetails user) {
        return user == null ? null : user.userId();
    }
}
