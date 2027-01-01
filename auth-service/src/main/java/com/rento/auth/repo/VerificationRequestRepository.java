package com.rento.auth.repo;

import com.rento.auth.domain.VerificationRequest;
import com.rento.auth.domain.VerificationRequestStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VerificationRequestRepository extends JpaRepository<VerificationRequest, String> {
    Optional<VerificationRequest> findFirstByUserIdOrderByCreatedAtDesc(String userId);
    Page<VerificationRequest> findByStatusOrderByCreatedAtAsc(VerificationRequestStatus status, Pageable pageable);
    Page<VerificationRequest> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
