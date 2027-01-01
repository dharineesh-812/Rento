package com.rento.payment.repo;

import com.rento.payment.domain.WebhookEvent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, String> {
    Optional<WebhookEvent> findByProviderAndExternalEventId(String provider, String externalEventId);
}
