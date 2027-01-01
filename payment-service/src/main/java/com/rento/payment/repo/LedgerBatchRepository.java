package com.rento.payment.repo;

import com.rento.payment.domain.LedgerBatch;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerBatchRepository extends JpaRepository<LedgerBatch, String> {
    boolean existsByBusinessRef(String businessRef);
}
