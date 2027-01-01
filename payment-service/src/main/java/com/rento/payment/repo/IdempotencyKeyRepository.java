package com.rento.payment.repo;

import com.rento.payment.domain.IdempotencyKey;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, String> {
    Optional<IdempotencyKey> findByActorIdAndOperationAndRequestKey(String actorId, String operation, String key);
}
