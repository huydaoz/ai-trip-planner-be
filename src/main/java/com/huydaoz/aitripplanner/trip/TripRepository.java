package com.huydaoz.aitripplanner.trip;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripRepository extends JpaRepository<TripEntity, UUID> {
    List<TripEntity> findAllByUser_IdOrderByUpdatedAtDesc(UUID userId);

    List<TripEntity> findAllBySessionKeyOrderByUpdatedAtDesc(String sessionKey);

    List<TripEntity> findAllBySessionKeyOrderByCreatedAtAsc(String sessionKey);

    Optional<TripEntity> findByIdAndUser_Id(UUID id, UUID userId);

    Optional<TripEntity> findByIdAndSessionKey(UUID id, String sessionKey);

    Optional<TripEntity> findByShareToken(String shareToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select trip from TripEntity trip where trip.id = :tripId and trip.user.id = :userId")
    Optional<TripEntity> findOwnedByUserForUpdate(
            @Param("tripId") UUID tripId,
            @Param("userId") UUID userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select trip from TripEntity trip where trip.id = :tripId and trip.sessionKey = :sessionKey")
    Optional<TripEntity> findOwnedBySessionForUpdate(
            @Param("tripId") UUID tripId,
            @Param("sessionKey") String sessionKey
    );
}
