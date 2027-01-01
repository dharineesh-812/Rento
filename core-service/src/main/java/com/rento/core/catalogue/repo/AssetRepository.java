package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.Asset;
import com.rento.core.catalogue.domain.AssetStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AssetRepository extends JpaRepository<Asset, String>, JpaSpecificationExecutor<Asset> {
    Page<Asset> findByOwnerIdOrderByCreatedAtDesc(String ownerId, Pageable pageable);
    Page<Asset> findByOwnerIdAndStatusOrderByCreatedAtDesc(String ownerId, AssetStatus status, Pageable pageable);
    Page<Asset> findByStatusOrderByCreatedAtDesc(AssetStatus status, Pageable pageable);
}
