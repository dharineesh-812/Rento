package com.rento.core.catalogue.repo;

import com.rento.core.catalogue.domain.Category;
import com.rento.core.catalogue.domain.CategoryStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, String> {
    List<Category> findByStatusOrderByNameAsc(CategoryStatus status);
    Optional<Category> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
