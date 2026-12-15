package com.huydaoz.aitripplanner.trip;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiSuggestionRepository extends JpaRepository<AiSuggestionEntity, UUID> {
    List<AiSuggestionEntity> findAllByTrip_IdAndStatus(UUID tripId, AiSuggestionStatus status);

    List<AiSuggestionEntity> findAllByTrip_IdOrderByCreatedAtDesc(UUID tripId);

    Optional<AiSuggestionEntity> findByIdAndTrip_Id(UUID id, UUID tripId);

    @Modifying
    @Query("""
            delete from AiSuggestionEntity suggestion
            where suggestion.trip.id = :tripId
              and suggestion.status = :status
              and suggestion.id <> :exceptId
            """)
    void deleteOtherSuggestions(
            @Param("tripId") UUID tripId,
            @Param("status") AiSuggestionStatus status,
            @Param("exceptId") UUID exceptId
    );
}
