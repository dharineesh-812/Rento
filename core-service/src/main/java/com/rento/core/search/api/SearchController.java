package com.rento.core.search.api;

import com.rento.core.api.PageResponse;
import com.rento.core.catalogue.domain.ConditionCode;
import com.rento.core.search.service.SearchService;
import com.rento.core.security.AuthenticatedUser;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assets")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public PageResponse<SearchDtos.AssetCard> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String unit,
            @RequestParam(required = false) BigDecimal minRate,
            @RequestParam(required = false) BigDecimal maxRate,
            @RequestParam(required = false) Instant startAt,
            @RequestParam(required = false) Instant endAt,
            @RequestParam(required = false) ConditionCode condition,
            @RequestParam(required = false, defaultValue = "RECENT") String sort,
            @PageableDefault(size = 20) Pageable pageable) {
        SearchDtos.SearchCriteria criteria = new SearchDtos.SearchCriteria(
                keyword, categoryId, city, unit, minRate, maxRate, startAt, endAt, condition, sort);
        return searchService.search(criteria, pageable);
    }

    @GetMapping("/{id}/availability")
    public List<SearchDtos.AvailabilityInterval> availability(
            @PathVariable String id,
            @RequestParam Instant from,
            @RequestParam Instant to) {
        return searchService.getAvailability(id, from, to);
    }

    @PostMapping("/{id}/availability-blocks")
    public ResponseEntity<SearchDtos.BlockResponse> createBlock(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody SearchDtos.CreateBlockRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(searchService.createBlock(actor, id, request));
    }

    @DeleteMapping("/{id}/availability-blocks/{blockId}")
    public ResponseEntity<Void> deleteBlock(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @PathVariable String blockId) {
        searchService.deleteBlock(actor, id, blockId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/favorite")
    public ResponseEntity<Void> addFavorite(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id) {
        searchService.addFavorite(actor, id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/favorite")
    public ResponseEntity<Void> removeFavorite(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id) {
        searchService.removeFavorite(actor, id);
        return ResponseEntity.noContent().build();
    }

    // Static route /favorites matched before /{id}
    @GetMapping("/favorites")
    public PageResponse<SearchDtos.AssetCard> listFavorites(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PageableDefault(size = 20) Pageable pageable) {
        return searchService.listFavorites(actor, pageable);
    }
}
