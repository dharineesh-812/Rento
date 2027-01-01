package com.rento.core.booking.repo;

import com.rento.core.booking.domain.AssetPricingRule;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetPricingRuleRepository extends JpaRepository<AssetPricingRule, String> {
    Optional<AssetPricingRule> findTopByAssetIdOrderByRuleVersionDesc(String assetId);
}
