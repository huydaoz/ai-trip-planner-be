package com.huydaoz.aitripplanner.trip;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripPlanOverrideRepository extends JpaRepository<TripPlanOverrideEntity, UUID> {

    @Query("select o from TripPlanOverrideEntity o where o.trip.id = :tripId")
    List<TripPlanOverrideEntity> findAllByTripId(@Param("tripId") UUID tripId);

    @Query("select o from TripPlanOverrideEntity o where o.trip.id = :tripId and o.place.id = :placeId")
    Optional<TripPlanOverrideEntity> findByTripIdAndPlaceId(@Param("tripId") UUID tripId, @Param("placeId") UUID placeId);

    @Query("delete from TripPlanOverrideEntity o where o.trip.id = :tripId and o.action = 'REMOVE'")
    void deleteRemovalsByTripId(@Param("tripId") UUID tripId);
}