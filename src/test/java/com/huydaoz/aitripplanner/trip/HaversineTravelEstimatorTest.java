package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class HaversineTravelEstimatorTest {
    private final HaversineTravelEstimator estimator = new HaversineTravelEstimator();

    @Test
    void sameCoordinatesHaveNoTravelAndSlowerModesTakeAtLeastAsLong() {
        BigDecimal latitude = new BigDecimal("21.028500");
        BigDecimal longitude = new BigDecimal("105.854200");
        TravelEstimate zeroDistance = estimator.estimate(
                latitude, longitude, latitude, longitude, TransportMode.CAR);
        TravelEstimate motorbike = estimator.estimate(
                latitude, longitude,
                new BigDecimal("21.038500"), longitude,
                TransportMode.MOTORBIKE
        );
        TravelEstimate walkTaxi = estimator.estimate(
                latitude, longitude,
                new BigDecimal("21.038500"), longitude,
                TransportMode.WALK_TAXI
        );

        assertEquals(0, zeroDistance.distanceMeters());
        assertEquals(0, zeroDistance.durationMinutes());
        assertTrue(motorbike.distanceMeters() > 0);
        assertEquals(motorbike.distanceMeters(), walkTaxi.distanceMeters());
        assertTrue(walkTaxi.durationMinutes() >= motorbike.durationMinutes());
    }
}
