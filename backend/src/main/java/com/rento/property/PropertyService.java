package com.rento.property;

import com.rento.api.PageResponse;
import com.rento.api.error.ApiException;
import com.rento.auth.AuthenticatedUser;
import com.rento.user.UserRole;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;
    private final PropertyImageStorage imageStorage;
    private final int maxImagesPerProperty;

    public PropertyService(
            PropertyRepository propertyRepository,
            PropertyImageRepository imageRepository,
            PropertyImageStorage imageStorage,
            @Value("${rento.uploads.max-images-per-property:8}") int maxImagesPerProperty) {
        this.propertyRepository = propertyRepository;
        this.imageRepository = imageRepository;
        this.imageStorage = imageStorage;
        this.maxImagesPerProperty = maxImagesPerProperty;
    }

    @Transactional
    public PropertyResponse create(AuthenticatedUser actor, PropertyRequest request) {
        requireOwner(actor);
        Property property = new Property(
                actor.id(),
                request.title().trim(),
                request.description().trim(),
                request.city().trim(),
                request.address().trim(),
                request.type(),
                request.bedrooms(),
                request.monthlyRent(),
                request.deposit());
        Property saved = propertyRepository.save(property);
        return PropertyResponse.from(saved, List.of());
    }

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "monthlyRent", "bedrooms");
    private static final int MAX_PAGE_SIZE = 50;

    @Transactional(readOnly = true)
    public PageResponse<PropertyResponse> list(
            AuthenticatedUser actor,
            PropertySearchCriteria criteria,
            Pageable pageable) {
        if (criteria != null
                && criteria.minRent() != null
                && criteria.maxRent() != null
                && criteria.minRent().compareTo(criteria.maxRent()) > 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_FILTER",
                    "minRent cannot be greater than maxRent");
        }

        Pageable safePageable = sanitizePageable(pageable);
        Specification<Property> spec;
        if (actor != null && actor.role() == UserRole.ADMIN) {
            spec = PropertySpecifications.matching(criteria, null, null);
        } else if (actor != null && actor.role() == UserRole.OWNER) {
            spec = PropertySpecifications.matching(criteria, null, actor.id());
        } else {
            spec = PropertySpecifications.matching(criteria, PropertyStatus.PUBLISHED, null);
        }

        Page<Property> page = propertyRepository.findAll(spec, safePageable);
        return PageResponse.from(page.map(this::toResponse));
    }

    private Pageable sanitizePageable(Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), MAX_PAGE_SIZE);
        Sort safeSort = Sort.unsorted();
        for (Sort.Order order : pageable.getSort()) {
            if (ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                safeSort = safeSort.and(Sort.by(order));
            }
        }
        if (safeSort.isUnsorted()) {
            safeSort = Sort.by(Sort.Direction.DESC, "createdAt");
        }
        return PageRequest.of(Math.max(pageable.getPageNumber(), 0), size, safeSort);
    }

    @Transactional(readOnly = true)
    public PropertyResponse getById(AuthenticatedUser actor, Long id) {
        Property property = findProperty(id);
        enforceReadVisibility(actor, property);
        return toResponse(property);
    }

    @Transactional
    public PropertyResponse update(AuthenticatedUser actor, Long id, PropertyRequest request) {
        requireOwner(actor);
        Property property = findProperty(id);
        requirePropertyOwner(actor, property);

        if (property.getStatus() == PropertyStatus.ARCHIVED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS",
                    "Archived listings cannot be edited");
        }

        property.updateDetails(
                request.title().trim(),
                request.description().trim(),
                request.city().trim(),
                request.address().trim(),
                request.type(),
                request.bedrooms(),
                request.monthlyRent(),
                request.deposit());

        // Per blueprint rule: editing a PUBLISHED listing returns it to PENDING for re-review
        if (property.getStatus() == PropertyStatus.PUBLISHED) {
            property.setStatus(PropertyStatus.PENDING);
        }

        Property saved = propertyRepository.save(property);
        return toResponse(saved);
    }

    @Transactional
    public PropertyResponse archive(AuthenticatedUser actor, Long id) {
        requireOwner(actor);
        Property property = findProperty(id);
        requirePropertyOwner(actor, property);

        property.setStatus(PropertyStatus.ARCHIVED);
        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public PropertyResponse submitForReview(AuthenticatedUser actor, Long id) {
        requireOwner(actor);
        Property property = findProperty(id);
        requirePropertyOwner(actor, property);

        if (property.getStatus() != PropertyStatus.DRAFT && property.getStatus() != PropertyStatus.REJECTED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS",
                    "Only DRAFT or REJECTED listings can be submitted for review");
        }

        property.setStatus(PropertyStatus.PENDING);
        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public PropertyImageResponse uploadImage(AuthenticatedUser actor, Long propertyId, MultipartFile file) {
        requireOwner(actor);
        Property property = findProperty(propertyId);
        requirePropertyOwner(actor, property);

        if (property.getStatus() == PropertyStatus.ARCHIVED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS",
                    "Cannot upload images to an archived listing");
        }

        long currentCount = imageRepository.countByPropertyId(propertyId);
        if (currentCount >= maxImagesPerProperty) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "MAX_IMAGES_REACHED",
                    "A listing can have at most " + maxImagesPerProperty + " images");
        }

        PropertyImageStorage.StoredImage stored = imageStorage.store(file);
        PropertyImage image = new PropertyImage(
                propertyId,
                stored.storedFileName(),
                stored.contentType(),
                (int) currentCount);
        return PropertyImageResponse.from(imageRepository.save(image));
    }

    @Transactional(readOnly = true)
    public ImagePayload loadImage(AuthenticatedUser actor, Long propertyId, Long imageId) {
        Property property = findProperty(propertyId);
        enforceReadVisibility(actor, property);
        PropertyImage image = imageRepository.findByIdAndPropertyId(imageId, propertyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found"));
        return new ImagePayload(imageStorage.load(image.getPath()), image.getContentType());
    }

    @Transactional
    public PropertyResponse adminDecision(AuthenticatedUser actor, Long id, PropertyDecision decision) {
        if (actor == null || actor.role() != UserRole.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Admin access is required");
        }
        Property property = findProperty(id);
        if (property.getStatus() != PropertyStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS",
                    "Only PENDING listings can be approved or rejected");
        }
        property.setStatus(decision == PropertyDecision.APPROVE
                ? PropertyStatus.PUBLISHED
                : PropertyStatus.REJECTED);
        return toResponse(propertyRepository.save(property));
    }

    private Property findProperty(Long id) {
        return propertyRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PROPERTY_NOT_FOUND", "Property not found"));
    }

    private void requireOwner(AuthenticatedUser actor) {
        if (actor == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required");
        }
        if (actor.role() != UserRole.OWNER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only owners can manage listings");
        }
    }

    private void requirePropertyOwner(AuthenticatedUser actor, Property property) {
        if (!property.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not own this listing");
        }
    }

    private void enforceReadVisibility(AuthenticatedUser actor, Property property) {
        if (property.getStatus() == PropertyStatus.PUBLISHED) {
            return;
        }
        if (actor != null && actor.role() == UserRole.ADMIN) {
            return;
        }
        if (actor != null && actor.role() == UserRole.OWNER && property.getOwnerId().equals(actor.id())) {
            return;
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "PROPERTY_NOT_FOUND", "Property not found");
    }

    private PropertyResponse toResponse(Property property) {
        List<PropertyImage> images = imageRepository.findByPropertyIdOrderByPositionAsc(property.getId());
        return PropertyResponse.from(property, images);
    }

    public record ImagePayload(byte[] content, String contentType) {
    }
}
