package com.rento.property;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PropertyImageRepository extends JpaRepository<PropertyImage, Long> {

    List<PropertyImage> findByPropertyIdOrderByPositionAsc(Long propertyId);

    Optional<PropertyImage> findByIdAndPropertyId(Long id, Long propertyId);

    long countByPropertyId(Long propertyId);
}
