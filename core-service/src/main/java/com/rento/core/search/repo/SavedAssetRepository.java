package com.rento.core.search.repo;

import com.rento.core.catalogue.domain.Asset;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.search.domain.SavedAsset;
import com.rento.core.search.domain.SavedAssetId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavedAssetRepository extends JpaRepository<SavedAsset, SavedAssetId> {

    @Query("""
            SELECT a FROM SavedAsset s
            JOIN Asset a ON a.id = s.id.assetId
            WHERE s.id.userId = :userId AND a.status = :status
            ORDER BY s.createdAt DESC, a.id ASC
            """)
    Page<Asset> findSavedAssets(
            @Param("userId") String userId,
            @Param("status") AssetStatus status,
            Pageable pageable);
}
