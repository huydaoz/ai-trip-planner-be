package com.huydaoz.aitripplanner.trip;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripPlanOverrideRepository extends JpaRepository<TripPlanOverrideEntity, TripPlanOverrideId> {
    @Query("""
            select override from TripPlanOverrideEntity override
            join fetch override.place
            where override.trip.id = :tripId
            order by override.createdAt asc, override.id.placeId asc
            """)
    List<TripPlanOverrideEntity> findAllByTripId(@Param("tripId") UUID tripId);
}
