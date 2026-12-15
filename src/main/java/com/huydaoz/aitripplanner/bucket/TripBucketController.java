package com.huydaoz.aitripplanner.bucket;

import com.huydaoz.aitripplanner.api.ApiResponse;
import com.huydaoz.aitripplanner.auth.AppUserDetails;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/trip-bucket")
@Tag(name = "Trip bucket", description = "Manage selected places for guest and account trips")
@SecurityRequirements({
        @SecurityRequirement(name = "Bearer Authentication"),
        @SecurityRequirement(name = "Guest Session Key")
})
public class TripBucketController {
    private final TripBucketService tripBucketService;

    public TripBucketController(TripBucketService tripBucketService) {
        this.tripBucketService = tripBucketService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<TripBucketResponse>> get(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip bucket",
                tripBucketService.get(userId(user), sessionKey)
        ));
    }

    @PostMapping("/items")
    public ResponseEntity<ApiResponse<TripBucketResponse>> add(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @Valid @RequestBody TripBucketItemRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Place added to trip bucket",
                tripBucketService.add(userId(user), sessionKey, request)
        ));
    }

    @PutMapping("/items/{placeId}")
    public ResponseEntity<ApiResponse<TripBucketResponse>> update(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @PathVariable UUID placeId,
            @Valid @RequestBody TripBucketItemUpdateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Trip bucket item updated",
                tripBucketService.update(userId(user), sessionKey, placeId, request)
        ));
    }

    @DeleteMapping("/items/{placeId}")
    public ResponseEntity<ApiResponse<TripBucketResponse>> remove(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader(name = "X-Session-Key", required = false) String sessionKey,
            @PathVariable UUID placeId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Place removed from trip bucket",
                tripBucketService.remove(userId(user), sessionKey, placeId)
        ));
    }

    @PostMapping("/sync")
    public ResponseEntity<ApiResponse<TripBucketResponse>> sync(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestHeader("X-Session-Key") @NotBlank @Size(max = 128) String sessionKey
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Guest trip bucket merged into account",
                tripBucketService.mergeGuestBucket(userId(user), sessionKey)
        ));
    }

    private UUID userId(AppUserDetails user) {
        return user == null ? null : user.userId();
    }
}
