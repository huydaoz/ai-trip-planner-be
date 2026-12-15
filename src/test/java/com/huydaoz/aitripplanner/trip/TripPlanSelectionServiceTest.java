package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.bucket.TripBucketItemEntity;
import com.huydaoz.aitripplanner.bucket.TripBucketItemRepository;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceUpsertRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TripPlanSelectionServiceTest {

    @Test
    void appliesTripSpecificOverridesWithoutChangingTheSharedBucketItems() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketItemRepository bucketItemRepository = mock(TripBucketItemRepository.class);
        TripPlanOverrideRepository overrideRepository = mock(TripPlanOverrideRepository.class);
        TripPlanSelectionService selectionService =
                new TripPlanSelectionService(bucketItemRepository, overrideRepository);
        TripBucketEntity bucket = new TripBucketEntity(UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Trip",
                        "Origin",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.854200"),
                        java.time.OffsetDateTime.parse("2026-12-15T08:00:00+07:00"),
                        300,
                        TransportMode.CAR,
                        TripPace.BALANCED
                ),
                now
        );
        PlaceEntity removedPlace = place("Removed");
        PlaceEntity retainedPlace = place("Retained");
        PlaceEntity addedPlace = place("Trip-only addition");
        when(bucketItemRepository.findAllByBucketId(bucket.getId())).thenReturn(List.of(
                new TripBucketItemEntity(bucket, removedPlace, false, null, now),
                new TripBucketItemEntity(bucket, retainedPlace, true, "Shared note", now)
        ));
        when(overrideRepository.findAllByTripId(trip.getId())).thenReturn(List.of(
                new TripPlanOverrideEntity(trip, removedPlace, TripPlanOverrideAction.REMOVE, now),
                new TripPlanOverrideEntity(trip, addedPlace, TripPlanOverrideAction.ADD, now.plusSeconds(1))
        ));

        List<TripPlanPlaceSelection> selections = selectionService.getSelections(trip);

        assertEquals(List.of(retainedPlace.getId(), addedPlace.getId()), selections.stream()
                .map(selection -> selection.place().getId())
                .toList());
        assertEquals("Shared note", selections.get(0).note());
        assertEquals(true, selections.get(0).mustVisit());
        assertEquals(false, selections.get(1).mustVisit());

        TripStopEntity retainedStop = stop(trip, retainedPlace, 1, true, "Shared note", now);
        TripStopEntity addedStop = stop(trip, addedPlace, 2, false, null, now);
        assertTrue(selectionService.matchesStops(trip, List.of(retainedStop, addedStop)));
        assertFalse(selectionService.matchesStops(
                trip,
                List.of(stop(trip, retainedPlace, 1, false, "Shared note", now), addedStop)
        ));
    }

    private PlaceEntity place(String name) {
        return new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        name,
                        PlaceCategory.LANDMARK,
                        null,
                        null,
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.854200"),
                        30,
                        null,
                        null,
                        null
                ),
                null,
                Instant.now()
        );
    }

    private TripStopEntity stop(
            TripEntity trip,
            PlaceEntity place,
            int position,
            boolean mustVisit,
            String note,
            Instant now
    ) {
        return new TripStopEntity(
                trip,
                place,
                position,
                mustVisit,
                note,
                5,
                0,
                500,
                trip.getStartDatetime().plusSeconds(300),
                trip.getStartDatetime().plusSeconds(2100),
                false,
                now
        );
    }
}
