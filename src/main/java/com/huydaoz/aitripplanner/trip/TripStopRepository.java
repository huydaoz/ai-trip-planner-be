package com.huydaoz.aitripplanner.trip;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripStopRepository extends JpaRepository<TripStopEntity, UUID> {
    List<TripStopEntity> findAllByTrip_IdOrderByPositionAsc(UUID tripId);
}
