package com.huydaoz.aitripplanner.place;

import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaceRepository extends JpaRepository<PlaceEntity, UUID> {

    @Query("""
            select place from PlaceEntity place
            where (:category is null or place.category = :category)
              and (:city is null or lower(place.city) = lower(cast(:city as string)))
              and (:district is null or lower(place.district) = lower(cast(:district as string)))
              and (:search is null
                   or lower(place.name) like lower(concat('%', cast(:search as string), '%'))
                   or lower(place.address) like lower(concat('%', cast(:search as string), '%'))
                   or lower(place.city) like lower(concat('%', cast(:search as string), '%'))
                   or lower(place.district) like lower(concat('%', cast(:search as string), '%')))
            """)
    Page<PlaceEntity> search(
            @Param("category") PlaceCategory category,
            @Param("city") String city,
            @Param("district") String district,
            @Param("search") String search,
            Pageable pageable
    );

    Optional<PlaceEntity> findByIdAndCustomTrueAndCreatedBy_Id(UUID id, UUID userId);

    List<PlaceEntity> findAllByLatitudeBetweenAndLongitudeBetween(
            BigDecimal minLatitude,
            BigDecimal maxLatitude,
            BigDecimal minLongitude,
            BigDecimal maxLongitude
    );
}
