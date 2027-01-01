package com.rento.core.rental.repo;

import com.rento.core.rental.domain.ReturnInspection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReturnInspectionRepository extends JpaRepository<ReturnInspection, String> {
    Optional<ReturnInspection> findByBookingId(String bookingId);
}
