package com.rento.favourite;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class FavouriteId implements Serializable {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "property_id", nullable = false)
    private Long propertyId;

    protected FavouriteId() {
    }

    public FavouriteId(Long userId, Long propertyId) {
        this.userId = userId;
        this.propertyId = propertyId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getPropertyId() {
        return propertyId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FavouriteId that)) {
            return false;
        }
        return Objects.equals(userId, that.userId) && Objects.equals(propertyId, that.propertyId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, propertyId);
    }
}
