package com.huydaoz.aitripplanner.place;

import com.huydaoz.aitripplanner.api.ApiResponse;
import com.huydaoz.aitripplanner.api.PageResponse;
import com.huydaoz.aitripplanner.auth.AppUserDetails;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/places")
@Tag(name = "Places", description = "Search the catalog and manage custom places")
@SecurityRequirement(name = "Bearer Authentication")
public class PlaceController {
    private final PlaceService placeService;

    public PlaceController(PlaceService placeService) {
        this.placeService = placeService;
    }

    @GetMapping
    @SecurityRequirements
    public ResponseEntity<ApiResponse<PageResponse<PlaceResponse>>> search(
            @RequestParam(required = false) PlaceCategory category,
            @RequestParam(required = false) @Size(max = 120) String city,
            @RequestParam(required = false) @Size(max = 120) String district,
            @RequestParam(name = "q", required = false) @Size(max = 100) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Places",
                placeService.search(category, city, district, query, page, size)
        ));
    }

    @GetMapping("/{id}")
    @SecurityRequirements
    public ResponseEntity<ApiResponse<PlaceResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Place", placeService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PlaceResponse>> create(
            @Valid @RequestBody PlaceUpsertRequest request,
            @AuthenticationPrincipal AppUserDetails user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Custom place created",
                placeService.create(request, user.userId())
        ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PlaceResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody PlaceUpsertRequest request,
            @AuthenticationPrincipal AppUserDetails user
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Custom place updated",
                placeService.update(id, request, user.userId())
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, String>>> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal AppUserDetails user
    ) {
        placeService.delete(id, user.userId());
        return ResponseEntity.ok(ApiResponse.success("Custom place deleted", Map.of()));
    }
}
