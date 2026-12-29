package com.rento.property;

import com.rento.api.PageResponse;
import com.rento.auth.AuthenticatedUser;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/properties")
public class PropertyController {

    private final PropertyService propertyService;

    public PropertyController(PropertyService propertyService) {
        this.propertyService = propertyService;
    }

    @PostMapping
    public ResponseEntity<PropertyResponse> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody PropertyRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(propertyService.create(actor, request));
    }

    @GetMapping
    public PageResponse<PropertyResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) PropertyType type,
            @RequestParam(required = false) Integer bedrooms,
            @RequestParam(required = false) BigDecimal minRent,
            @RequestParam(required = false) BigDecimal maxRent,
            @PageableDefault(size = 20) Pageable pageable) {
        PropertySearchCriteria criteria = new PropertySearchCriteria(city, type, bedrooms, minRent, maxRent);
        return propertyService.list(actor, criteria, pageable);
    }

    @GetMapping("/{id}")
    public PropertyResponse getById(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id) {
        return propertyService.getById(actor, id);
    }

    @PutMapping("/{id}")
    public PropertyResponse update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id,
            @Valid @RequestBody PropertyRequest request) {
        return propertyService.update(actor, id, request);
    }

    @PostMapping("/{id}/archive")
    public PropertyResponse archive(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id) {
        return propertyService.archive(actor, id);
    }

    @PostMapping("/{id}/submit")
    public PropertyResponse submitForReview(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id) {
        return propertyService.submitForReview(actor, id);
    }

    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PropertyImageResponse> uploadImage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(propertyService.uploadImage(actor, id, file));
    }

    @GetMapping("/{id}/images/{imageId}")
    public ResponseEntity<byte[]> getImage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id,
            @PathVariable Long imageId) {
        PropertyService.ImagePayload payload = propertyService.loadImage(actor, id, imageId);
        return ResponseEntity
                .ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .body(payload.content());
    }
}
