package com.rento.core.rental.repo;

import com.rento.core.rental.domain.HandoverChallenge;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HandoverChallengeRepository extends JpaRepository<HandoverChallenge, String> {
    Optional<HandoverChallenge> findTopByHandoverIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(String handoverId);
}
