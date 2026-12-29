package com.rento.favourite;

import com.rento.property.Property;
import com.rento.property.PropertyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavouriteRepository extends JpaRepository<Favourite, FavouriteId> {

    @Query("""
            SELECT p FROM Favourite f
            JOIN Property p ON p.id = f.id.propertyId
            WHERE f.id.userId = :userId AND p.status = :status
            ORDER BY f.createdAt DESC
            """)
    Page<Property> findFavouriteProperties(
            @Param("userId") Long userId,
            @Param("status") PropertyStatus status,
            Pageable pageable);
}
