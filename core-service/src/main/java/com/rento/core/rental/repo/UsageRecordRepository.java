package com.rento.core.rental.repo;

import com.rento.core.rental.domain.UsageRecord;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsageRecordRepository extends JpaRepository<UsageRecord, String> {
    List<UsageRecord> findByBookingIdOrderByObservedAtAsc(String bookingId);
    Optional<UsageRecord> findByIdAndBookingId(String id, String bookingId);
}
