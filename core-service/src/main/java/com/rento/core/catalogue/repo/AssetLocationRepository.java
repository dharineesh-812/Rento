package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.AssetLocation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetLocationRepository extends JpaRepository<AssetLocation, String> {
}
