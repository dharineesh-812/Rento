package com.rento.favourite;

import com.rento.api.PageResponse;
import com.rento.auth.AuthenticatedUser;
import com.rento.property.PropertyResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/favourites")
public class FavouriteController {

    private final FavouriteService favouriteService;

    public FavouriteController(FavouriteService favouriteService) {
        this.favouriteService = favouriteService;
    }

    @PutMapping("/{propertyId}")
    public ResponseEntity<Void> add(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long propertyId) {
        favouriteService.add(actor, propertyId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{propertyId}")
    public ResponseEntity<Void> remove(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long propertyId) {
        favouriteService.remove(actor, propertyId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public PageResponse<PropertyResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PageableDefault(size = 20) Pageable pageable) {
        return favouriteService.list(actor, pageable);
    }
}
