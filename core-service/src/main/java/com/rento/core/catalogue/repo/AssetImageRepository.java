package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.AssetImage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetImageRepository extends JpaRepository<AssetImage, String> {
    List<AssetImage> findByAssetIdOrderByPositionAsc(String assetId);
    Optional<AssetImage> findByIdAndAssetId(String id, String assetId);
    long countByAssetId(String assetId);
}
