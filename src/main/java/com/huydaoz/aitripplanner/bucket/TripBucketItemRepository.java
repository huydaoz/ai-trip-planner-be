package com.huydaoz.aitripplanner.bucket;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripBucketItemRepository extends JpaRepository<TripBucketItemEntity, TripBucketItemId> {

    @EntityGraph(attributePaths = "place")
    @Query("""
            select item from TripBucketItemEntity item
            where item.bucket.id = :bucketId
            order by item.createdAt asc, item.place.id asc
            """)
    List<TripBucketItemEntity> findAllByBucketId(@Param("bucketId") UUID bucketId);
}
