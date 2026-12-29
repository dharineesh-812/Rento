package com.rento.favourite;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "favourites")
public class Favourite {

    @EmbeddedId
    private FavouriteId id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Favourite() {
    }

    public Favourite(Long userId, Long propertyId) {
        this.id = new FavouriteId(userId, propertyId);
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public FavouriteId getId() {
        return id;
    }

    public Long getUserId() {
        return id.getUserId();
    }

    public Long getPropertyId() {
        return id.getPropertyId();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
