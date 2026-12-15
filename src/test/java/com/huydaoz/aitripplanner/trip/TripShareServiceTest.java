package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceUpsertRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripShareServiceTest {
    private TripService tripService;
    private TripRepository tripRepository;
    private TripStopRepository tripStopRepository;
    private TripShareService tripShareService;

    @BeforeEach
    void setUp() {
        tripService = mock(TripService.class);
        tripRepository = mock(TripRepository.class);
        tripStopRepository = mock(TripStopRepository.class);
        tripShareService = new TripShareService(tripService, tripRepository, tripStopRepository);
    }

    @Test
    void createsOneStableHighEntropyLinkForFinalizedTripsOnly() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripEntity trip = trip(now);
        UUID userId = UUID.randomUUID();
        when(tripService.getOwnedEntityForUpdate(trip.getId(), userId, null)).thenReturn(trip);

        TripShareLinkResponse first = tripShareService.createShareLink(trip.getId(), userId, null);
        TripShareLinkResponse second = tripShareService.createShareLink(trip.getId(), userId, null);

        assertTrue(first.shareToken().matches("[A-Za-z0-9_-]{43}"));
        assertEquals(first.shareToken(), second.shareToken());
        verify(tripRepository).save(trip);
    }

    @Test
    void rejectsShareLinksForTripsThatAreNotFinalized() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                request(),
                now
        );
        when(tripService.getOwnedEntityForUpdate(trip.getId(), null, trip.getSessionKey()))
                .thenReturn(trip);

        ApiException error = assertThrows(
                ApiException.class,
                () -> tripShareService.createShareLink(trip.getId(), null, trip.getSessionKey())
        );

        assertEquals("Only finalized trips can be shared", error.getMessage());
        verify(tripRepository, never()).save(trip);
    }

    @Test
    void revokesAnExistingLinkAndPersistsTheChange() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripEntity trip = trip(now);
        trip.enableSharing("A".repeat(43), now);
        when(tripService.getOwnedEntityForUpdate(
                trip.getId(), null, trip.getSessionKey())).thenReturn(trip);

        tripShareService.revokeShareLink(trip.getId(), null, trip.getSessionKey());

        assertNull(trip.getShareToken());
        verify(tripRepository).save(trip);
    }

    @Test
    void exposesOnlyThePublicItinerarySnapshot() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripEntity trip = trip(now);
        String token = "A".repeat(43);
        trip.enableSharing(token, now);
        PlaceEntity place = new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        "Cafe",
                        PlaceCategory.CAFE,
                        null,
                        "Private-address",
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        new BigDecimal("21.030000"),
                        new BigDecimal("105.860000"),
                        60,
                        null,
                        null,
                        null
                ),
                null,
                now
        );
        TripStopEntity stop = new TripStopEntity(
                trip,
                place,
                1,
                true,
                "Private note",
                60,
                10,
                0,
                1000,
                now.plusSeconds(600),
                now.plusSeconds(4200),
                false,
                now
        );
        when(tripRepository.findByShareToken(token)).thenReturn(Optional.of(trip));
        when(tripStopRepository.findAllByTrip_IdOrderByPositionAsc(trip.getId()))
                .thenReturn(List.of(stop));

        SharedTripResponse response = tripShareService.getSharedTrip(token);

        assertEquals("Cafe", response.itinerary().stops().get(0).placeName());
        assertEquals(PlaceCategory.CAFE, response.itinerary().stops().get(0).category());
        assertEquals("Private-address", response.itinerary().stops().get(0).address());
        assertEquals(1, response.itinerary().stops().get(0).position());
        assertEquals(60, response.itinerary().totalVisitMinutes());
    }

    @Test
    void returnsNotFoundForMalformedShareTokens() {
        ApiException error = assertThrows(
                ApiException.class,
                () -> tripShareService.getSharedTrip("invalid")
        );

        assertEquals("Shared trip not found", error.getMessage());
        verify(tripRepository, never()).findByShareToken("invalid");
    }

    private TripEntity trip(Instant now) {
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                request(),
                now
        );
        trip.updateEstimate(1000, 70, now);
        trip.finalizePlan(now);
        return trip;
    }

    private TripConstraintsRequest request() {
        return new TripConstraintsRequest(
                "A day in Hanoi",
                "Hoan Kiem",
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                OffsetDateTime.of(2026, 12, 20, 8, 0, 0, 0, ZoneOffset.ofHours(7)),
                180,
                TransportMode.WALK_TAXI,
                TripPace.BALANCED
        );
    }
}
