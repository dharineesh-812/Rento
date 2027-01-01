package com.rento.core.booking.repo;

import com.rento.core.booking.domain.BookingStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingStatusHistoryRepository extends JpaRepository<BookingStatusHistory, String> {
}
