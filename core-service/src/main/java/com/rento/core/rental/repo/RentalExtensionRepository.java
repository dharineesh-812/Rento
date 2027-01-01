package com.rento.core.rental.repo;

import com.rento.core.rental.domain.RentalExtension;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RentalExtensionRepository extends JpaRepository<RentalExtension, String> {
    boolean existsByBookingIdAndStatusIn(String bookingId, Collection<String> statuses);
}
