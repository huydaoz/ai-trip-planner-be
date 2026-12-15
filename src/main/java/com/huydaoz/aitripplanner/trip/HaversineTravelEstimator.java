package com.huydaoz.aitripplanner.trip;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class HaversineTravelEstimator {
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final double ROAD_DISTANCE_FACTOR = 1.3;

    public TravelEstimate estimate(
            BigDecimal fromLatitude,
            BigDecimal fromLongitude,
            BigDecimal toLatitude,
            BigDecimal toLongitude,
            TransportMode mode
    ) {
        double straightLineMeters = haversineMeters(
                fromLatitude.doubleValue(),
                fromLongitude.doubleValue(),
                toLatitude.doubleValue(),
                toLongitude.doubleValue()
        );
        int roadDistanceMeters = (int) Math.ceil(straightLineMeters * ROAD_DISTANCE_FACTOR);
        double speedMetersPerMinute = speedKilometersPerHour(mode) * 1000.0 / 60.0;
        int durationMinutes = (int) Math.ceil(roadDistanceMeters / speedMetersPerMinute);
        return new TravelEstimate(roadDistanceMeters, durationMinutes);
    }

    private double haversineMeters(
            double fromLatitude,
            double fromLongitude,
            double toLatitude,
            double toLongitude
    ) {
        double latitudeDelta = Math.toRadians(toLatitude - fromLatitude);
        double longitudeDelta = Math.toRadians(toLongitude - fromLongitude);
        double fromLatitudeRadians = Math.toRadians(fromLatitude);
        double toLatitudeRadians = Math.toRadians(toLatitude);

        double a = Math.pow(Math.sin(latitudeDelta / 2), 2)
                + Math.cos(fromLatitudeRadians)
                * Math.cos(toLatitudeRadians)
                * Math.pow(Math.sin(longitudeDelta / 2), 2);
        double boundedA = Math.min(1.0, Math.max(0.0, a));
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(boundedA));
    }

    private double speedKilometersPerHour(TransportMode mode) {
        return switch (mode) {
            case MOTORBIKE -> 25.0;
            case CAR -> 20.0;
            case WALK_TAXI -> 18.0;
        };
    }
}
