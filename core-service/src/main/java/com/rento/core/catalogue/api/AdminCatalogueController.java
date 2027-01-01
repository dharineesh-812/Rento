package com.rento.core.catalogue.api;

import com.rento.core.api.GlobalExceptionHandler;
import com.rento.core.api.PageResponse;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.catalogue.service.CatalogueService;
import com.rento.core.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminCatalogueController {

    private final CatalogueService catalogueService;

    public AdminCatalogueController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @PostMapping("/categories")
    public ResponseEntity<CatalogueDtos.CategoryResponse> createCategory(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody CatalogueDtos.CreateCategoryRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogueService.createCategory(
                admin, request, GlobalExceptionHandler.traceId(servletRequest)));
    }

    @PatchMapping("/categories/{id}")
    public CatalogueDtos.CategoryResponse updateCategory(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.UpdateCategoryRequest request,
            HttpServletRequest servletRequest) {
        return catalogueService.updateCategory(
                admin, id, request, GlobalExceptionHandler.traceId(servletRequest));
    }

    @PostMapping("/categories/{id}/attributes")
    public ResponseEntity<CatalogueDtos.AttributeResponse> addAttribute(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.CreateAttributeRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogueService.addAttribute(
                admin, id, request, GlobalExceptionHandler.traceId(servletRequest)));
    }

    @GetMapping("/assets")
    public PageResponse<CatalogueDtos.AssetResponse> listAssets(
            @RequestParam(required = false) AssetStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return catalogueService.listAdminAssets(status, pageable);
    }

    @PostMapping("/assets/{id}/decision")
    public CatalogueDtos.AssetResponse decideAsset(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable String id,
            @Valid @RequestBody CatalogueDtos.AssetDecisionRequest request,
            HttpServletRequest servletRequest) {
        return catalogueService.adminDecision(
                admin, id, request, GlobalExceptionHandler.traceId(servletRequest));
    }
}
