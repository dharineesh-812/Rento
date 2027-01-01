package com.rento.core.search.repo;

import com.rento.core.search.domain.AvailabilityBlock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AvailabilityBlockRepository extends JpaRepository<AvailabilityBlock, String> {

    @Query("""
            SELECT b FROM AvailabilityBlock b
            WHERE b.assetId = :assetId
              AND b.startAt < :to
              AND b.endAt > :from
            ORDER BY b.startAt ASC
            """)
    List<AvailabilityBlock> findOverlapping(
            @Param("assetId") String assetId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    Optional<AvailabilityBlock> findByIdAndAssetId(String id, String assetId);
}
