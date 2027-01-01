package com.rento.core.rental.repo;

import com.rento.core.rental.domain.Handover;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HandoverRepository extends JpaRepository<Handover, String> {
    Optional<Handover> findByBookingId(String bookingId);
}
