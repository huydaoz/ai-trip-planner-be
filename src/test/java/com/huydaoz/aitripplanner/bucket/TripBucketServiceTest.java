package com.huydaoz.aitripplanner.bucket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceRepository;
import com.huydaoz.aitripplanner.place.PlaceUpsertRequest;
import com.huydaoz.aitripplanner.security.GuestSessionKeyService;
import com.huydaoz.aitripplanner.trip.TripService;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripBucketServiceTest {
    private TripBucketRepository bucketRepository;
    private TripBucketItemRepository itemRepository;
    private TripService tripService;
    private TripBucketService tripBucketService;

    @BeforeEach
    void setUp() {
        bucketRepository = mock(TripBucketRepository.class);
        itemRepository = mock(TripBucketItemRepository.class);
        PlaceRepository placeRepository = mock(PlaceRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        tripService = mock(TripService.class);
        tripBucketService = new TripBucketService(
                bucketRepository,
                itemRepository,
                placeRepository,
                userRepository,
                new GuestSessionKeyService(),
                tripService
        );
    }

    @Test
    void createsGuestBucketWithRandomSessionCredential() {
        when(bucketRepository.save(any(TripBucketEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.findAllByBucketId(any()))
                .thenReturn(List.of());

        TripBucketResponse response = tripBucketService.get(null, null);

        assertNotNull(response.id());
        assertNotNull(response.sessionKey());
        assertTrue(response.sessionKey().matches("[A-Za-z0-9_-]{43}"));
        assertTrue(response.items().isEmpty());
    }

    @Test
    void mergesGuestItemsWithoutDroppingMustVisitOrAccountNote() {
        UUID userId = UUID.randomUUID();
        UUID placeId = UUID.randomUUID();
        Instant now = Instant.now();
        UserEntity user = new UserEntity(
                userId, "huy@example.com", "hash", "Huy", now, now);
        TripBucketEntity userBucket = new TripBucketEntity(
                UUID.randomUUID(), user, null, now);
        TripBucketEntity guestBucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        PlaceEntity place = new PlaceEntity(
                placeId,
                placeRequest(),
                null,
                now
        );
        TripBucketItemEntity guestItem = new TripBucketItemEntity(
                guestBucket, place, true, "Guest note", now);
        TripBucketItemEntity accountItem = new TripBucketItemEntity(
                userBucket, place, false, "Account note", now);
        TripBucketItemId accountItemId = new TripBucketItemId(userBucket.getId(), placeId);

        when(bucketRepository.findBySessionKey(guestBucket.getSessionKey()))
                .thenReturn(Optional.of(guestBucket));
        when(bucketRepository.findByUser_Id(userId)).thenReturn(Optional.of(userBucket));
        when(itemRepository.findAllByBucketId(guestBucket.getId()))
                .thenReturn(List.of(guestItem));
        when(itemRepository.findById(accountItemId)).thenReturn(Optional.of(accountItem));
        when(itemRepository.findAllByBucketId(userBucket.getId()))
                .thenReturn(List.of(accountItem));

        TripBucketResponse response =
                tripBucketService.mergeGuestBucket(userId, guestBucket.getSessionKey());

        assertEquals(1, response.items().size());
        assertTrue(response.items().get(0).mustVisit());
        assertEquals("Account note", response.items().get(0).note());
        assertNull(response.sessionKey());
        verify(itemRepository).save(accountItem);
        verify(tripService).transferGuestTrips(
                guestBucket.getSessionKey(), user, userBucket);
        verify(bucketRepository).delete(guestBucket);
    }

    private PlaceUpsertRequest placeRequest() {
        return new PlaceUpsertRequest(
                "Cafe demo",
                PlaceCategory.CAFE,
                null,
                null,
                "Hanoi",
                null,
                "Asia/Ho_Chi_Minh",
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                60,
                null,
                null,
                null
        );
    }
}
