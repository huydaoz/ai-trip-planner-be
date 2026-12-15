package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.bucket.TripBucketRepository;
import com.huydaoz.aitripplanner.security.GuestSessionKeyService;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripService {
    private final TripRepository tripRepository;
    private final TripBucketRepository bucketRepository;
    private final UserRepository userRepository;
    private final GuestSessionKeyService guestSessionKeyService;

    public TripService(
            TripRepository tripRepository,
            TripBucketRepository bucketRepository,
            UserRepository userRepository,
            GuestSessionKeyService guestSessionKeyService
    ) {
        this.tripRepository = tripRepository;
        this.bucketRepository = bucketRepository;
        this.userRepository = userRepository;
        this.guestSessionKeyService = guestSessionKeyService;
    }

    @Transactional
    public TripResponse create(UUID userId, String sessionKey, TripConstraintsRequest request) {
        Owner owner = resolveOwner(userId, sessionKey);
        Instant now = Instant.now();
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                owner.bucket(),
                owner.user(),
                owner.sessionKey(),
                request,
                now
        );
        return toResponse(tripRepository.save(trip));
    }

    @Transactional(readOnly = true)
    public List<TripResponse> list(UUID userId, String sessionKey) {
        if (userId != null) {
            return tripRepository.findAllByUser_IdOrderByUpdatedAtDesc(userId)
                    .stream().map(this::toResponse).toList();
        }
        Owner owner = resolveOwner(null, sessionKey);
        return tripRepository.findAllBySessionKeyOrderByUpdatedAtDesc(owner.sessionKey())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TripResponse get(UUID id, UUID userId, String sessionKey) {
        return toResponse(findOwnedTrip(id, userId, sessionKey));
    }

    @Transactional(readOnly = true)
    public TripEntity getOwnedEntity(UUID id, UUID userId, String sessionKey) {
        return findOwnedTrip(id, userId, sessionKey);
    }

    @Transactional
    public TripEntity getOwnedEntityForUpdate(UUID id, UUID userId, String sessionKey) {
        if (userId != null) {
            return tripRepository.findOwnedByUserForUpdate(id, userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trip not found"));
        }
        Owner owner = resolveOwner(null, sessionKey);
        return tripRepository.findOwnedBySessionForUpdate(id, owner.sessionKey())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trip not found"));
    }

    public void ensureEditable(TripEntity trip) {
        if (trip.getStatus() == TripStatus.FINALIZED) {
            throw new ApiException(HttpStatus.CONFLICT, "Finalized trips cannot be modified");
        }
    }

    public void ensureFinalizable(TripEntity trip) {
        if (trip.getStatus() != TripStatus.OPTIMIZED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Calculate or optimize the trip before finalizing it"
            );
        }
    }

    @Transactional
    public TripResponse updateConstraints(
            UUID id,
            UUID userId,
            String sessionKey,
            TripConstraintsRequest request
    ) {
        TripEntity trip = getOwnedEntityForUpdate(id, userId, sessionKey);
        ensureEditable(trip);
        trip.updateConstraints(request, Instant.now());
        return toResponse(trip);
    }

    @Transactional
    public void transferGuestTrips(
            String sessionKey,
            UserEntity user,
            TripBucketEntity destinationBucket
    ) {
        Instant now = Instant.now();
        tripRepository.findAllBySessionKeyOrderByCreatedAtAsc(sessionKey)
                .forEach(trip -> trip.transferTo(user, destinationBucket, now));
    }

    private TripEntity findOwnedTrip(UUID id, UUID userId, String sessionKey) {
        if (userId != null) {
            return tripRepository.findByIdAndUser_Id(id, userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trip not found"));
        }
        Owner owner = resolveOwner(null, sessionKey);
        return tripRepository.findByIdAndSessionKey(id, owner.sessionKey())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trip not found"));
    }

    private Owner resolveOwner(UUID userId, String sessionKey) {
        if (userId != null) {
            UserEntity user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
            TripBucketEntity bucket = bucketRepository.findByUser_Id(userId).orElse(null);
            return new Owner(user, bucket, null);
        }

        if (sessionKey == null || sessionKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "X-Session-Key is required for guest trips");
        }
        guestSessionKeyService.validate(sessionKey);
        TripBucketEntity bucket = bucketRepository.findBySessionKey(sessionKey)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trip bucket not found"));
        return new Owner(null, bucket, sessionKey);
    }

    TripResponse toResponse(TripEntity trip) {
        return new TripResponse(
                trip.getId(),
                trip.getBucket() == null ? null : trip.getBucket().getId(),
                trip.getName(),
                trip.getOriginName(),
                trip.getOriginLatitude(),
                trip.getOriginLongitude(),
                trip.getStartDatetime(),
                trip.getBudgetMinutes(),
                trip.getTransportMode(),
                trip.getPace(),
                trip.getStatus(),
                trip.isOverTime(),
                trip.getOverTimeMinutes(),
                trip.getTotalDistanceMeters(),
                trip.getTotalEstimatedMinutes(),
                trip.getCreatedAt(),
                trip.getUpdatedAt()
        );
    }

    private record Owner(UserEntity user, TripBucketEntity bucket, String sessionKey) {
    }
}
