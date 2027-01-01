package com.rento.payment.repo;

import com.rento.payment.domain.PaymentTransaction;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, String> {
    Optional<PaymentTransaction> findByProviderPaymentId(String providerPaymentId);
    boolean existsByOrderIdAndStatus(String orderId, String status);
}
