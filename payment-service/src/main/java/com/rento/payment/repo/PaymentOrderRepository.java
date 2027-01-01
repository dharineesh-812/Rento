package com.rento.payment.repo;

import com.rento.payment.domain.PaymentOrder;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, String> {
    Optional<PaymentOrder> findByProviderAndProviderOrderId(String provider, String providerOrderId);
    Optional<PaymentOrder> findByPurposeAndInstructionId(String purpose, String instructionId);
    Page<PaymentOrder> findByPayerIdOrderByCreatedAtDesc(String payerId, Pageable pageable);
    Page<PaymentOrder> findByBookingIdOrderByCreatedAtDesc(String bookingId, Pageable pageable);
}
