package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.CategoryAttribute;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryAttributeRepository extends JpaRepository<CategoryAttribute, String> {
    List<CategoryAttribute> findByCategoryIdOrderByPositionAsc(String categoryId);
    Optional<CategoryAttribute> findByIdAndCategoryId(String id, String categoryId);
    boolean existsByCategoryIdAndCodeIgnoreCase(String categoryId, String code);
}
