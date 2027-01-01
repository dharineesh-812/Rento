package com.rento.core.catalogue.api;

import com.rento.core.api.PageResponse;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.catalogue.service.CatalogueService;
import com.rento.core.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/assets")
public class AssetController {

    private final CatalogueService catalogueService;

    public AssetController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @PostMapping
    public ResponseEntity<CatalogueDtos.AssetResponse> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody CatalogueDtos.CreateAssetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogueService.createAsset(actor, request));
    }

    // Static route /mine must match before /{id}
    @GetMapping("/mine")
    public PageResponse<CatalogueDtos.AssetResponse> mine(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) AssetStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return catalogueService.listMine(actor, status, pageable);
    }

    @GetMapping("/{id}")
    public CatalogueDtos.AssetResponse get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id) {
        return catalogueService.getAsset(actor, id);
    }

    @PatchMapping("/{id}")
    public CatalogueDtos.AssetResponse update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.UpdateAssetRequest request) {
        return catalogueService.updateAsset(actor, id, request);
    }

    @PutMapping("/{id}/location")
    public CatalogueDtos.LocationResponse upsertLocation(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.LocationRequest request) {
        return catalogueService.upsertLocation(actor, id, request);
    }

    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CatalogueDtos.AssetImageResponse> uploadImage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @RequestParam("image") MultipartFile image,
            @RequestParam(required = false) String altText) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogueService.uploadImage(actor, id, image, altText));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ResponseEntity<Void> deleteImage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @PathVariable String imageId) {
        catalogueService.deleteImage(actor, id, imageId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/images/{imageId}")
    public ResponseEntity<byte[]> getImage(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @PathVariable String imageId) {
        CatalogueService.ImagePayload payload = catalogueService.loadImage(actor, id, imageId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(payload.mimeType())).body(payload.content());
    }

    @PostMapping("/{id}/submit")
    public CatalogueDtos.AssetResponse submit(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.VersionRequest request) {
        return catalogueService.submitForReview(actor, id, request);
    }

    @PostMapping("/{id}/pause")
    public CatalogueDtos.AssetResponse pause(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.VersionRequest request) {
        return catalogueService.transitionOwnerStatus(actor, id, AssetStatus.PAUSED, request);
    }

    @PostMapping("/{id}/resume")
    public CatalogueDtos.AssetResponse resume(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.VersionRequest request) {
        return catalogueService.transitionOwnerStatus(actor, id, AssetStatus.PUBLISHED, request);
    }

    @PostMapping("/{id}/archive")
    public CatalogueDtos.AssetResponse archive(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.VersionRequest request) {
        return catalogueService.transitionOwnerStatus(actor, id, AssetStatus.ARCHIVED, request);
    }
}
