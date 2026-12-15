package com.huydaoz.aitripplanner.bucket;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceRepository;
import com.huydaoz.aitripplanner.security.GuestSessionKeyService;
import com.huydaoz.aitripplanner.trip.TripService;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripBucketService {
    private final TripBucketRepository bucketRepository;
    private final TripBucketItemRepository itemRepository;
    private final PlaceRepository placeRepository;
    private final UserRepository userRepository;
    private final GuestSessionKeyService guestSessionKeyService;
    private final TripService tripService;

    public TripBucketService(
            TripBucketRepository bucketRepository,
            TripBucketItemRepository itemRepository,
            PlaceRepository placeRepository,
            UserRepository userRepository,
            GuestSessionKeyService guestSessionKeyService,
            TripService tripService
    ) {
        this.bucketRepository = bucketRepository;
        this.itemRepository = itemRepository;
        this.placeRepository = placeRepository;
        this.userRepository = userRepository;
        this.guestSessionKeyService = guestSessionKeyService;
        this.tripService = tripService;
    }

    @Transactional
    public TripBucketResponse get(UUID userId, String sessionKey) {
        return toResponse(resolveBucket(userId, sessionKey, true));
    }

    @Transactional
    public TripBucketResponse add(
            UUID userId,
            String sessionKey,
            TripBucketItemRequest request
    ) {
        TripBucketEntity bucket = resolveBucket(userId, sessionKey, true);
        PlaceEntity place = placeRepository.findById(request.placeId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Place not found"));
        TripBucketItemId itemId = new TripBucketItemId(bucket.getId(), place.getId());
        TripBucketItemEntity item = itemRepository.findById(itemId)
                .orElseGet(() -> new TripBucketItemEntity(
                        bucket,
                        place,
                        request.mustVisit(),
                        request.note(),
                        Instant.now()
                ));
        item.updatePreferences(request.mustVisit(), request.note());
        itemRepository.save(item);
        bucket.touch(Instant.now());
        return toResponse(bucket);
    }

    @Transactional
    public TripBucketResponse update(
            UUID userId,
            String sessionKey,
            UUID placeId,
            TripBucketItemUpdateRequest request
    ) {
        TripBucketEntity bucket = resolveBucket(userId, sessionKey, false);
        TripBucketItemEntity item = itemRepository.findById(
                        new TripBucketItemId(bucket.getId(), placeId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Place is not in this trip bucket"));
        item.updatePreferences(request.mustVisit(), request.note());
        bucket.touch(Instant.now());
        return toResponse(bucket);
    }

    @Transactional
    public TripBucketResponse remove(UUID userId, String sessionKey, UUID placeId) {
        TripBucketEntity bucket = resolveBucket(userId, sessionKey, false);
        TripBucketItemEntity item = itemRepository.findById(
                        new TripBucketItemId(bucket.getId(), placeId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Place is not in this trip bucket"));
        itemRepository.delete(item);
        bucket.touch(Instant.now());
        return toResponse(bucket);
    }

    @Transactional
    public TripBucketResponse mergeGuestBucket(UUID userId, String sessionKey) {
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Login is required to sync a guest bucket");
        }
        TripBucketEntity guestBucket = resolveBucket(null, sessionKey, false);
        TripBucketEntity userBucket = resolveBucket(userId, null, true);

        List<TripBucketItemEntity> guestItems =
                itemRepository.findAllByBucketId(guestBucket.getId());
        for (TripBucketItemEntity guestItem : guestItems) {
            TripBucketItemId userItemId = new TripBucketItemId(
                    userBucket.getId(),
                    guestItem.getPlace().getId()
            );
            TripBucketItemEntity userItem = itemRepository.findById(userItemId)
                    .orElseGet(() -> new TripBucketItemEntity(
                            userBucket,
                            guestItem.getPlace(),
                            guestItem.isMustVisit(),
                            guestItem.getNote(),
                            guestItem.getCreatedAt()
                    ));
            userItem.mergePreferences(guestItem);
            itemRepository.save(userItem);
        }

        Instant now = Instant.now();
        userBucket.touch(now);
        tripService.transferGuestTrips(sessionKey, userBucket.getUser(), userBucket);
        bucketRepository.delete(guestBucket);
        return toResponse(userBucket);
    }

    private TripBucketEntity resolveBucket(UUID userId, String sessionKey, boolean createIfMissing) {
        if (userId != null) {
            return bucketRepository.findByUser_Id(userId)
                    .orElseGet(() -> createIfMissing ? createUserBucket(userId) : missingBucket());
        }
        if (sessionKey == null || sessionKey.isBlank()) {
            if (!createIfMissing) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "X-Session-Key is required for guest requests");
            }
            return createGuestBucket();
        }
        guestSessionKeyService.validate(sessionKey);
        return bucketRepository.findBySessionKey(sessionKey)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trip bucket not found"));
    }

    private TripBucketEntity createUserBucket(UUID userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        Instant now = Instant.now();
        return bucketRepository.save(new TripBucketEntity(UUID.randomUUID(), user, null, now));
    }

    private TripBucketEntity createGuestBucket() {
        String sessionKey = guestSessionKeyService.generate();
        Instant now = Instant.now();
        return bucketRepository.save(new TripBucketEntity(
                UUID.randomUUID(), null, sessionKey, now));
    }

    private TripBucketEntity missingBucket() {
        throw new ApiException(HttpStatus.NOT_FOUND, "Trip bucket not found");
    }

    private TripBucketResponse toResponse(TripBucketEntity bucket) {
        List<TripBucketItemResponse> items =
                itemRepository.findAllByBucketId(bucket.getId())
                        .stream()
                        .map(this::toItemResponse)
                        .toList();
        String sessionKey = bucket.getUser() == null ? bucket.getSessionKey() : null;
        return new TripBucketResponse(bucket.getId(), sessionKey, items, bucket.getUpdatedAt());
    }

    private TripBucketItemResponse toItemResponse(TripBucketItemEntity item) {
        PlaceEntity place = item.getPlace();
        return new TripBucketItemResponse(
                place.getId(),
                place.getName(),
                place.getCategory(),
                place.getAddress(),
                place.getLatitude(),
                place.getLongitude(),
                place.getAverageVisitMinutes(),
                item.isMustVisit(),
                item.getNote(),
                item.getCreatedAt()
        );
    }
}
