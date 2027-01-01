package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.AssetAttributeValue;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetAttributeValueRepository extends JpaRepository<AssetAttributeValue, String> {
    List<AssetAttributeValue> findByAssetId(String assetId);
    Optional<AssetAttributeValue> findByAssetIdAndAttributeId(String assetId, String attributeId);
}
