package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class RouteSuggestionCalculator {
    private static final double METERS_PER_DEGREE_LATITUDE = 111_320.0;
    private final HaversineTravelEstimator travelEstimator;
    private final OpeningHoursScheduler openingHoursScheduler;

    public RouteSuggestionCalculator(
            HaversineTravelEstimator travelEstimator,
            OpeningHoursScheduler openingHoursScheduler
    ) {
        this.travelEstimator = travelEstimator;
        this.openingHoursScheduler = openingHoursScheduler;
    }

    public Optional<GeoBoundingBox> boundingBox(
            TripEntity trip,
            List<TripStopEntity> stops,
            int radiusMeters
    ) {
        if (stops.isEmpty()) {
            return Optional.empty();
        }

        List<Point> route = routePoints(trip, stops);
        double minLatitude = route.stream().mapToDouble(Point::latitude).min().orElseThrow();
        double maxLatitude = route.stream().mapToDouble(Point::latitude).max().orElseThrow();
        double minLongitude = route.stream().mapToDouble(Point::longitude).min().orElseThrow();
        double maxLongitude = route.stream().mapToDouble(Point::longitude).max().orElseThrow();
        double latitudePadding = radiusMeters / METERS_PER_DEGREE_LATITUDE;
        double referenceLatitude = (minLatitude + maxLatitude) / 2.0;
        double longitudeScale = METERS_PER_DEGREE_LATITUDE
                * Math.max(0.01, Math.cos(Math.toRadians(referenceLatitude)));
        double longitudePadding = radiusMeters / longitudeScale;

        return Optional.of(new GeoBoundingBox(
                decimal(Math.max(-90.0, minLatitude - latitudePadding)),
                decimal(Math.min(90.0, maxLatitude + latitudePadding)),
                decimal(Math.max(-180.0, minLongitude - longitudePadding)),
                decimal(Math.min(180.0, maxLongitude + longitudePadding))
        ));
    }

    public Optional<RouteSuggestionFit> fit(
            TripEntity trip,
            List<TripStopEntity> stops,
            PlaceEntity candidate,
            int radiusMeters
    ) {
        if (stops.isEmpty() || trip.isOverTime()) {
            return Optional.empty();
        }

        List<Point> route = routePoints(trip, stops);
        Point candidatePoint = point(candidate);
        double distanceToRoute = Double.MAX_VALUE;
        for (int index = 0; index < route.size() - 1; index++) {
            distanceToRoute = Math.min(
                    distanceToRoute,
                    distanceToSegmentMeters(candidatePoint, route.get(index), route.get(index + 1))
            );
        }
        int distanceToRouteMeters = (int) Math.ceil(distanceToRoute);
        if (distanceToRouteMeters > radiusMeters) {
            return Optional.empty();
        }

        RouteSuggestionFit bestFit = null;
        for (int insertionPosition = 0; insertionPosition <= stops.size(); insertionPosition++) {
            Point from = insertionPosition == 0
                    ? route.get(0)
                    : point(stops.get(insertionPosition - 1));
            Instant departure = insertionPosition == 0
                    ? trip.getStartDatetime()
                    : stops.get(insertionPosition - 1).getPlannedEndAt();
            if (departure == null) {
                continue;
            }

            TravelEstimate travelToCandidate = estimate(trip, from, candidatePoint);
            Instant arrival = departure.plusSeconds((long) travelToCandidate.durationMinutes() * 60);
            var schedule = openingHoursScheduler.schedule(
                    arrival,
                    candidate.getAverageVisitMinutes(),
                    candidate.getOpenTime(),
                    candidate.getCloseTime(),
                    candidate.getTimezoneId()
            );
            if (schedule.conflict()) {
                continue;
            }

            int addedTravelMinutes = travelToCandidate.durationMinutes();
            if (insertionPosition < stops.size()) {
                Point next = point(stops.get(insertionPosition));
                TravelEstimate travelFromCandidate = estimate(trip, candidatePoint, next);
                TravelEstimate replacedTravel = estimate(trip, from, next);
                addedTravelMinutes = Math.max(
                        0,
                        travelToCandidate.durationMinutes()
                                + travelFromCandidate.durationMinutes()
                                - replacedTravel.durationMinutes()
                );
            }
            long additionalMinutes = (long) addedTravelMinutes
                    + schedule.waitingMinutes()
                    + candidate.getAverageVisitMinutes();
            long projectedTotalMinutes = trip.getTotalEstimatedMinutes() + additionalMinutes;
            if (additionalMinutes > Integer.MAX_VALUE
                    || projectedTotalMinutes > trip.getBudgetMinutes()) {
                continue;
            }

            RouteSuggestionFit fit = new RouteSuggestionFit(
                    distanceToRouteMeters,
                    (int) additionalMinutes,
                    insertionPosition + 1
            );
            if (bestFit == null || fit.estimatedAdditionalMinutes() < bestFit.estimatedAdditionalMinutes()) {
                bestFit = fit;
            }
        }
        return Optional.ofNullable(bestFit);
    }

    public int detourDistanceIfRemoved(TripEntity trip, List<TripStopEntity> stops, int position) {
        if (position < 0 || position >= stops.size() || position + 1 >= stops.size()) {
            return 0;
        }
        Point from = position == 0 ? routePoints(trip, stops).get(0) : point(stops.get(position - 1));
        Point current = point(stops.get(position));
        Point next = point(stops.get(position + 1));
        int distanceViaStop = estimate(trip, from, current).distanceMeters()
                + estimate(trip, current, next).distanceMeters();
        int directDistance = estimate(trip, from, next).distanceMeters();
        return Math.max(0, distanceViaStop - directDistance);
    }

    private List<Point> routePoints(TripEntity trip, List<TripStopEntity> stops) {
        List<Point> route = new ArrayList<>(stops.size() + 1);
        route.add(new Point(
                trip.getOriginLatitude().doubleValue(),
                trip.getOriginLongitude().doubleValue()
        ));
        stops.forEach(stop -> route.add(point(stop)));
        return route;
    }

    private Point point(TripStopEntity stop) {
        return new Point(
                stop.getLatitudeSnapshot().doubleValue(),
                stop.getLongitudeSnapshot().doubleValue()
        );
    }

    private Point point(PlaceEntity place) {
        return new Point(place.getLatitude().doubleValue(), place.getLongitude().doubleValue());
    }

    private TravelEstimate estimate(TripEntity trip, Point from, Point to) {
        return travelEstimator.estimate(
                BigDecimal.valueOf(from.latitude()),
                BigDecimal.valueOf(from.longitude()),
                BigDecimal.valueOf(to.latitude()),
                BigDecimal.valueOf(to.longitude()),
                trip.getTransportMode()
        );
    }

    private double distanceToSegmentMeters(Point point, Point start, Point end) {
        double latitudeScale = METERS_PER_DEGREE_LATITUDE;
        double longitudeScale = latitudeScale * Math.cos(Math.toRadians(point.latitude()));
        double startX = (start.longitude() - point.longitude()) * longitudeScale;
        double startY = (start.latitude() - point.latitude()) * latitudeScale;
        double endX = (end.longitude() - point.longitude()) * longitudeScale;
        double endY = (end.latitude() - point.latitude()) * latitudeScale;
        double segmentX = endX - startX;
        double segmentY = endY - startY;
        double segmentLengthSquared = segmentX * segmentX + segmentY * segmentY;
        if (segmentLengthSquared == 0.0) {
            return Math.hypot(startX, startY);
        }

        double projection = -(startX * segmentX + startY * segmentY) / segmentLengthSquared;
        double clampedProjection = Math.max(0.0, Math.min(1.0, projection));
        return Math.hypot(
                startX + clampedProjection * segmentX,
                startY + clampedProjection * segmentY
        );
    }

    private BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value);
    }

    private record Point(double latitude, double longitude) {
    }
}
