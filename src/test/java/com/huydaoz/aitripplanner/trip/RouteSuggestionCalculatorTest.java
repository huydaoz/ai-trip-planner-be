package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.huydaoz.aitripplanner.bucket.TripBucketEntity;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import com.huydaoz.aitripplanner.place.PlaceEntity;
import com.huydaoz.aitripplanner.place.PlaceUpsertRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RouteSuggestionCalculatorTest {
    private final RouteSuggestionCalculator calculator = new RouteSuggestionCalculator(
            new HaversineTravelEstimator(),
            new OpeningHoursScheduler()
    );

    @Test
    void acceptsNearbyCandidateOnlyWhenHoursAndRemainingBudgetAllowInsertion() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = trip(bucket, 300, now);
        PlaceEntity stopPlace = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.864200"),
                60,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );
        TripStopEntity stop = new TripStopEntity(
                trip,
                stopPlace,
                1,
                false,
                null,
                5,
                0,
                1000,
                trip.getStartDatetime().plusSeconds(300),
                trip.getStartDatetime().plusSeconds(3900),
                false,
                now
        );
        PlaceEntity candidate = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.859200"),
                20,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );

        RouteSuggestionFit fit = calculator.fit(trip, List.of(stop), candidate, 2_000).orElseThrow();

        assertTrue(fit.distanceToRouteMeters() <= 1);
        assertTrue(fit.estimatedAdditionalMinutes() >= 20);
        assertEquals(1, fit.insertionPosition());
    }

    @Test
    void rejectsPlacesOutsideCorridorOrWithImpossibleOpeningWindow() {
        Instant now = Instant.parse("2026-12-15T00:00:00Z");
        TripBucketEntity bucket = new TripBucketEntity(
                UUID.randomUUID(), null, "A".repeat(43), now);
        TripEntity trip = trip(bucket, 300, now);
        PlaceEntity stopPlace = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.864200"),
                60,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );
        TripStopEntity stop = new TripStopEntity(
                trip,
                stopPlace,
                1,
                false,
                null,
                5,
                0,
                1000,
                trip.getStartDatetime().plusSeconds(300),
                trip.getStartDatetime().plusSeconds(3900),
                false,
                now
        );
        PlaceEntity outsideCorridor = place(
                new BigDecimal("21.055500"),
                new BigDecimal("105.859200"),
                20,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0)
        );
        PlaceEntity impossibleHours = place(
                new BigDecimal("21.028500"),
                new BigDecimal("105.859200"),
                60,
                LocalTime.of(10, 0),
                LocalTime.of(10, 30)
        );

        assertTrue(calculator.fit(trip, List.of(stop), outsideCorridor, 2_000).isEmpty());
        assertTrue(calculator.fit(trip, List.of(stop), impossibleHours, 2_000).isEmpty());
    }

    private TripEntity trip(TripBucketEntity bucket, int budgetMinutes, Instant now) {
        TripEntity trip = new TripEntity(
                UUID.randomUUID(),
                bucket,
                null,
                bucket.getSessionKey(),
                new TripConstraintsRequest(
                        "Route test",
                        "Origin",
                        new BigDecimal("21.028500"),
                        new BigDecimal("105.854200"),
                        OffsetDateTime.of(
                                2026,
                                12,
                                15,
                                8,
                                0,
                                0,
                                0,
                                ZoneOffset.ofHours(7)
                        ),
                        budgetMinutes,
                        TransportMode.CAR,
                        TripPace.BALANCED
                ),
                now
        );
        trip.updateEstimate(1000, 60, now);
        return trip;
    }

    private PlaceEntity place(
            BigDecimal latitude,
            BigDecimal longitude,
            int visitMinutes,
            LocalTime opens,
            LocalTime closes
    ) {
        return new PlaceEntity(
                UUID.randomUUID(),
                new PlaceUpsertRequest(
                        "Candidate",
                        PlaceCategory.FOOD,
                        null,
                        null,
                        "Hanoi",
                        null,
                        "Asia/Ho_Chi_Minh",
                        latitude,
                        longitude,
                        visitMinutes,
                        opens,
                        closes,
                        null
                ),
                null,
                Instant.now()
        );
    }
}
