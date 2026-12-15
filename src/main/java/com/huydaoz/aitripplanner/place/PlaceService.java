package com.huydaoz.aitripplanner.place;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.api.PageResponse;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlaceService {
    private final PlaceRepository placeRepository;
    private final UserRepository userRepository;

    public PlaceService(PlaceRepository placeRepository, UserRepository userRepository) {
        this.placeRepository = placeRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<PlaceResponse> search(
            PlaceCategory category,
            String city,
            String district,
            String query,
            int page,
            int size
    ) {
        Page<PlaceEntity> result = placeRepository.search(
                category,
                normalizeFilter(city),
                normalizeFilter(district),
                normalizeFilter(query),
                PageRequest.of(page, size, Sort.by("name").ascending().and(Sort.by("id").ascending()))
        );
        return PageResponse.from(result.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PlaceResponse get(UUID id) {
        PlaceEntity place = placeRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Place not found"));
        return toResponse(place);
    }

    @Transactional
    public PlaceResponse create(PlaceUpsertRequest request, UUID userId) {
        validateRequest(request);
        UserEntity creator = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        Instant now = Instant.now();
        return toResponse(placeRepository.save(
                new PlaceEntity(UUID.randomUUID(), request, creator, now)));
    }

    @Transactional
    public PlaceResponse update(UUID id, PlaceUpsertRequest request, UUID userId) {
        validateRequest(request);
        PlaceEntity place = findOwnedCustomPlace(id, userId);
        place.updateFrom(request, Instant.now());
        return toResponse(place);
    }

    @Transactional
    public void delete(UUID id, UUID userId) {
        placeRepository.delete(findOwnedCustomPlace(id, userId));
    }

    private PlaceEntity findOwnedCustomPlace(UUID id, UUID userId) {
        return placeRepository.findByIdAndCustomTrueAndCreatedBy_Id(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Custom place not found"));
    }

    private void validateRequest(PlaceUpsertRequest request) {
        if ((request.openTime() == null) != (request.closeTime() == null)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "openTime and closeTime must either both be provided or both be omitted"
            );
        }
        try {
            ZoneId.of(request.timezoneId().trim());
        } catch (DateTimeException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "timezoneId must be a valid IANA timezone");
        }
    }

    private String normalizeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private PlaceResponse toResponse(PlaceEntity place) {
        return new PlaceResponse(
                place.getId(),
                place.getName(),
                place.getCategory(),
                place.getDescription(),
                place.getAddress(),
                place.getCity(),
                place.getDistrict(),
                place.getTimezoneId(),
                place.getLatitude(),
                place.getLongitude(),
                place.getAverageVisitMinutes(),
                place.getOpenTime(),
                place.getCloseTime(),
                place.getEstimatedPrice(),
                place.isCustom(),
                place.getCreatedAt(),
                place.getUpdatedAt()
        );
    }
}
