package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.bucket.TripBucketRepository;
import com.huydaoz.aitripplanner.security.GuestSessionKeyService;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripServiceTest {
    private TripRepository tripRepository;
    private TripBucketRepository bucketRepository;
    private UserRepository userRepository;
    private TripService tripService;

    @BeforeEach
    void setUp() {
        tripRepository = mock(TripRepository.class);
        bucketRepository = mock(TripBucketRepository.class);
        userRepository = mock(UserRepository.class);
        tripService = new TripService(
                tripRepository,
                bucketRepository,
                userRepository,
                new GuestSessionKeyService()
        );
    }

    @Test
    void createsGuestDraftAttachedToItsBucketWithOffsetConvertedToInstant() {
        String sessionKey = "A".repeat(43);
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, sessionKey, Instant.now());
        when(bucketRepository.findBySessionKey(sessionKey)).thenReturn(Optional.of(bucket));
        when(tripRepository.save(any(TripEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TripResponse response = tripService.create(null, sessionKey, validRequest());

        assertEquals(bucket.getId(), response.bucketId());
        assertEquals(TripStatus.DRAFT, response.status());
        assertEquals(TransportMode.MOTORBIKE, response.transportMode());
        assertEquals(180, response.budgetMinutes());
        assertEquals(
                OffsetDateTime.of(2026, 12, 20, 8, 30, 0, 0, ZoneOffset.ofHours(7)).toInstant(),
                response.startDatetime()
        );
    }

    @Test
    void refusesGuestTripCreationWithoutSessionKey() {
        ApiException exception = assertThrows(
                ApiException.class,
                () -> tripService.create(null, null, validRequest())
        );

        assertEquals(400, exception.getStatus().value());
    }

    @Test
    void preventsModificationAfterTripIsFinalized() {
        Instant now = Instant.now();
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                validRequest(),
                now
        );
        trip.updateEstimate(1000, 60, now);
        trip.finalizePlan(now);

        ApiException exception = assertThrows(ApiException.class, () -> tripService.ensureEditable(trip));

        assertEquals(409, exception.getStatus().value());
    }

    @Test
    void transfersGuestDraftsToAccountAndBucketOnLoginSync() {
        String sessionKey = "A".repeat(43);
        Instant now = Instant.now();
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity(
                userId, "huy@example.com", "hash", "Huy", now, now);
        TripBucketEntity guestBucket = new TripBucketEntity(
                UUID.randomUUID(), null, sessionKey, now);
        TripBucketEntity userBucket = new TripBucketEntity(
                UUID.randomUUID(), user, null, now);
        TripEntity guestTrip = new TripEntity(
                UUID.randomUUID(), guestBucket, null, sessionKey, validRequest(), now);
        when(tripRepository.findAllBySessionKeyOrderByCreatedAtAsc(sessionKey))
                .thenReturn(List.of(guestTrip));

        tripService.transferGuestTrips(sessionKey, user, userBucket);

        assertEquals(userId, guestTrip.getUser().getId());
        assertEquals(userBucket.getId(), guestTrip.getBucket().getId());
        assertNull(guestTrip.getSessionKey());
    }

    private TripConstraintsRequest validRequest() {
        return new TripConstraintsRequest(
                "Hanoi half-day",
                "Hoan Kiem Lake",
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                OffsetDateTime.of(2026, 12, 20, 8, 30, 0, 0, ZoneOffset.ofHours(7)),
                180,
                TransportMode.MOTORBIKE,
                TripPace.BALANCED
        );
    }
}
