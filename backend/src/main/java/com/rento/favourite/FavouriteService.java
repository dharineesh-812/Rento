package com.rento.favourite;

import com.rento.api.PageResponse;
import com.rento.api.error.ApiException;
import com.rento.auth.AuthenticatedUser;
import com.rento.property.Property;
import com.rento.property.PropertyImageRepository;
import com.rento.property.PropertyRepository;
import com.rento.property.PropertyResponse;
import com.rento.property.PropertyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavouriteService {

    private static final int MAX_PAGE_SIZE = 50;

    private final FavouriteRepository favouriteRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;

    public FavouriteService(
            FavouriteRepository favouriteRepository,
            PropertyRepository propertyRepository,
            PropertyImageRepository imageRepository) {
        this.favouriteRepository = favouriteRepository;
        this.propertyRepository = propertyRepository;
        this.imageRepository = imageRepository;
    }

    @Transactional
    public void add(AuthenticatedUser actor, Long propertyId) {
        requireUser(actor);
        Property property = propertyRepository.findById(propertyId)
                .filter(existing -> existing.getStatus() == PropertyStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "PROPERTY_NOT_FOUND", "Property not found"));

        FavouriteId id = new FavouriteId(actor.id(), property.getId());
        if (!favouriteRepository.existsById(id)) {
            favouriteRepository.save(new Favourite(actor.id(), property.getId()));
        }
    }

    @Transactional
    public void remove(AuthenticatedUser actor, Long propertyId) {
        requireUser(actor);
        favouriteRepository.deleteById(new FavouriteId(actor.id(), propertyId));
    }

    @Transactional(readOnly = true)
    public PageResponse<PropertyResponse> list(AuthenticatedUser actor, Pageable pageable) {
        requireUser(actor);
        int size = Math.min(Math.max(pageable.getPageSize(), 1), MAX_PAGE_SIZE);
        Pageable safePageable = PageRequest.of(Math.max(pageable.getPageNumber(), 0), size);
        Page<Property> page = favouriteRepository.findFavouriteProperties(
                actor.id(), PropertyStatus.PUBLISHED, safePageable);
        return PageResponse.from(page.map(property ->
                PropertyResponse.from(property, imageRepository.findByPropertyIdOrderByPositionAsc(property.getId()))));
    }

    private void requireUser(AuthenticatedUser actor) {
        if (actor == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required");
        }
    }
}
