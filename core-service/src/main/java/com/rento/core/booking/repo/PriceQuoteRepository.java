package com.rento.core.booking.repo;

import com.rento.core.booking.domain.PriceQuote;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceQuoteRepository extends JpaRepository<PriceQuote, String> {
}
