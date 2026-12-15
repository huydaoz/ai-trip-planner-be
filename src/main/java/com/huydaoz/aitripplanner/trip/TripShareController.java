package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiResponse;
import com.huydaoz.aitripplanner.auth.AppUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Trip sharing", description = "Create and view public links for finalized itineraries")
@SecurityRequirements({
        @SecurityRequirement(name = "Bearer Authentication"),
        @SecurityRequirement(name = "Guest Session Key")
})
public class TripShareController {
    private final TripShareService tripShareService;

    public TripShareController(TripShareService tripShareService) {
        this.tripShareService = tripShareService;
    }

    @PostMapping("/trips/{id}/share")
    @Operation(summary = "Create or retrieve a public link for a finalized trip")
    public ResponseEntity<ApiResponse<TripShareLinkResponse>> createShareLink(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip share link",
                tripShareService.createShareLink(
                        id,
                        user == null ? null : user.userId(),
                        sessionKey
                )
        ));
    }

    @DeleteMapping("/trips/{id}/share")
    @Operation(summary = "Revoke a public link for a trip")
    public ResponseEntity<ApiResponse<Map<String, String>>> revokeShareLink(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        tripShareService.revokeShareLink(
                id,
                user == null ? null : user.userId(),
                sessionKey
        );
        return ResponseEntity.ok(ApiResponse.success("Trip share link revoked", Map.of()));
    }

    @GetMapping("/shared-trips/{token}")
    @Operation(summary = "View a public finalized itinerary")
    @SecurityRequirements
    public ResponseEntity<ApiResponse<SharedTripResponse>> getSharedTrip(
            @PathVariable String token
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Shared trip",
                tripShareService.getSharedTrip(token)
        ));
    }
}
