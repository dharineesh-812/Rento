package com.rento.core.booking.repo;

import com.rento.core.booking.domain.Booking;
import com.rento.core.booking.domain.BookingStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, String> {

    @Modifying
    @Query("""
            UPDATE Booking b SET b.status = 'EXPIRED', b.holdUntil = NULL
            WHERE b.assetId = :assetId
              AND b.status IN ('REQUESTED', 'APPROVED_PENDING_PAYMENT')
              AND b.holdUntil IS NOT NULL
              AND b.holdUntil <= :now
            """)
    int expireStaleHoldsForAsset(@Param("assetId") String assetId, @Param("now") Instant now);

    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.assetId = :assetId
              AND b.status IN :statuses
              AND b.startAt < :endAt
              AND b.endAt > :startAt
            """)
    boolean existsOverlapping(
            @Param("assetId") String assetId,
            @Param("statuses") Collection<BookingStatus> statuses,
            @Param("startAt") Instant startAt,
            @Param("endAt") Instant endAt);

    List<Booking> findByAssetIdAndStatusIn(String assetId, Collection<BookingStatus> statuses);

    Page<Booking> findByRenterIdOrderByCreatedAtDesc(String renterId, Pageable pageable);

    Page<Booking> findByOwnerIdOrderByCreatedAtDesc(String ownerId, Pageable pageable);
}
