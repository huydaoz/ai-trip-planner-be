package com.huydaoz.aitripplanner.bucket;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripBucketRepository extends JpaRepository<TripBucketEntity, UUID> {
    Optional<TripBucketEntity> findByUser_Id(UUID userId);

    Optional<TripBucketEntity> findBySessionKey(String sessionKey);
}
