package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, String> {
}
