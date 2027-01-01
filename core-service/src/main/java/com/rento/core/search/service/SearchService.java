package com.rento.core.search.service;

import com.rento.core.api.ApiException;
import com.rento.core.api.PageResponse;
import com.rento.core.catalogue.domain.Asset;
import com.rento.core.catalogue.domain.AssetImage;
import com.rento.core.catalogue.domain.AssetLocation;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.catalogue.domain.Category;
import com.rento.core.catalogue.repo.AssetImageRepository;
import com.rento.core.catalogue.repo.AssetLocationRepository;
import com.rento.core.catalogue.repo.AssetRepository;
import com.rento.core.catalogue.repo.CategoryRepository;
import com.rento.core.search.api.SearchDtos;
import com.rento.core.search.domain.AvailabilityBlock;
import com.rento.core.search.domain.SavedAsset;
import com.rento.core.search.domain.SavedAssetId;
import com.rento.core.search.repo.AvailabilityBlockRepository;
import com.rento.core.search.repo.SavedAssetRepository;
import com.rento.core.security.AuthenticatedUser;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class SearchService {

    private static final long MAX_CALENDAR_DAYS = 90;

    private final AssetRepository assetRepository;
    private final CategoryRepository categoryRepository;
    private final AssetLocationRepository locationRepository;
    private final AssetImageRepository imageRepository;
    private final AvailabilityBlockRepository blockRepository;
    private final SavedAssetRepository savedAssetRepository;

    public SearchService(
            AssetRepository assetRepository,
            CategoryRepository categoryRepository,
            AssetLocationRepository locationRepository,
            AssetImageRepository imageRepository,
            AvailabilityBlockRepository blockRepository,
            SavedAssetRepository savedAssetRepository) {
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
        this.locationRepository = locationRepository;
        this.imageRepository = imageRepository;
        this.blockRepository = blockRepository;
        this.savedAssetRepository = savedAssetRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<SearchDtos.AssetCard> search(SearchDtos.SearchCriteria criteria, Pageable pageable) {
        // Section 5.2 rule: never compare unrelated rate units
        boolean hasRateFilter = criteria.minRate() != null || criteria.maxRate() != null
                || "PRICE_ASC".equalsIgnoreCase(criteria.sort()) || "PRICE_DESC".equalsIgnoreCase(criteria.sort());
        if (hasRateFilter && !StringUtils.hasText(criteria.unit())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNIT_REQUIRED",
                    "Pricing unit is required when filtering or sorting by rate");
        }
        if (criteria.startAt() != null && criteria.endAt() != null
                && !criteria.endAt().isAfter(criteria.startAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE",
                    "endAt must be strictly after startAt");
        }

        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        Pageable safePageable = PageRequest.of(
                Math.max(pageable.getPageNumber(), 0),
                size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));

        Specification<Asset> spec = buildSpec(criteria);
        Page<Asset> page = assetRepository.findAll(spec, safePageable);
        return PageResponse.from(page.map(this::toCard));
    }

    @Transactional(readOnly = true)
    public List<SearchDtos.AvailabilityInterval> getAvailability(String assetId, Instant from, Instant to) {
        Asset asset = assetRepository.findById(assetId)
                .filter(a -> a.getStatus() == AssetStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found"));
        if (!to.isAfter(from) || Duration.between(from, to).toDays() > MAX_CALENDAR_DAYS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE",
                    "Availability window must have to > from and be at most 90 days");
        }
        return blockRepository.findOverlapping(asset.getId(), from, to).stream()
                .map(b -> new SearchDtos.AvailabilityInterval(b.getStartAt(), b.getEndAt(), b.getKind()))
                .toList();
    }

    @Transactional
    public SearchDtos.BlockResponse createBlock(
            AuthenticatedUser actor, String assetId, SearchDtos.CreateBlockRequest request) {
        Asset asset = requireOwnedAsset(actor, assetId);
        if (!request.endAt().isAfter(request.startAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE",
                    "endAt must be strictly after startAt");
        }
        AvailabilityBlock saved = blockRepository.save(new AvailabilityBlock(
                asset.getId(), request.startAt(), request.endAt(), request.reason().trim(), "OWNER_BLOCK"));
        return new SearchDtos.BlockResponse(
                saved.getId(), saved.getAssetId(), saved.getStartAt(), saved.getEndAt(),
                saved.getReason(), saved.getKind());
    }

    @Transactional
    public void deleteBlock(AuthenticatedUser actor, String assetId, String blockId) {
        requireOwnedAsset(actor, assetId);
        AvailabilityBlock block = blockRepository.findByIdAndAssetId(blockId, assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BLOCK_NOT_FOUND",
                        "Availability block not found"));
        blockRepository.delete(block);
    }

    @Transactional
    public void addFavorite(AuthenticatedUser actor, String assetId) {
        Asset asset = assetRepository.findById(assetId)
                .filter(a -> a.getStatus() == AssetStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found"));
        SavedAssetId id = new SavedAssetId(actor.id(), asset.getId());
        if (!savedAssetRepository.existsById(id)) {
            savedAssetRepository.save(new SavedAsset(actor.id(), asset.getId()));
        }
    }

    @Transactional
    public void removeFavorite(AuthenticatedUser actor, String assetId) {
        savedAssetRepository.deleteById(new SavedAssetId(actor.id(), assetId));
    }

    @Transactional(readOnly = true)
    public PageResponse<SearchDtos.AssetCard> listFavorites(AuthenticatedUser actor, Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        Pageable safe = PageRequest.of(Math.max(pageable.getPageNumber(), 0), size);
        return PageResponse.from(savedAssetRepository.findSavedAssets(actor.id(), AssetStatus.PUBLISHED, safe)
                .map(this::toCard));
    }

    private Specification<Asset> buildSpec(SearchDtos.SearchCriteria c) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), AssetStatus.PUBLISHED));

            if (StringUtils.hasText(c.categoryId())) {
                predicates.add(cb.equal(root.get("categoryId"), c.categoryId().trim()));
            }
            if (c.condition() != null) {
                predicates.add(cb.equal(root.get("conditionCode"), c.condition()));
            }
            if (StringUtils.hasText(c.keyword())) {
                String pattern = "%" + c.keyword().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }
            if (StringUtils.hasText(c.city())) {
                Subquery<String> locSub = query.subquery(String.class);
                Root<AssetLocation> loc = locSub.from(AssetLocation.class);
                locSub.select(loc.get("assetId"))
                        .where(cb.and(
                                cb.equal(loc.get("assetId"), root.get("id")),
                                cb.equal(cb.lower(loc.get("city")), c.city().trim().toLowerCase(Locale.ROOT))));
                predicates.add(cb.exists(locSub));
            }
            if (c.startAt() != null && c.endAt() != null) {
                Subquery<String> blockSub = query.subquery(String.class);
                Root<AvailabilityBlock> block = blockSub.from(AvailabilityBlock.class);
                blockSub.select(block.get("assetId"))
                        .where(cb.and(
                                cb.equal(block.get("assetId"), root.get("id")),
                                cb.lessThan(block.get("startAt"), c.endAt()),
                                cb.greaterThan(block.get("endAt"), c.startAt())));
                predicates.add(cb.not(cb.exists(blockSub)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Asset requireOwnedAsset(AuthenticatedUser actor, String assetId) {
        Asset asset = assetRepository.findById(assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found"));
        if (!asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not own this asset");
        }
        return asset;
    }

    private SearchDtos.AssetCard toCard(Asset asset) {
        Category cat = categoryRepository.findById(asset.getCategoryId()).orElse(null);
        AssetLocation loc = locationRepository.findById(asset.getId()).orElse(null);
        String imageUrl = imageRepository.findByAssetIdOrderByPositionAsc(asset.getId()).stream()
                .findFirst()
                .map(AssetImage::getId)
                .map(id -> "/api/v1/assets/" + asset.getId() + "/images/" + id)
                .orElse(null);
        return new SearchDtos.AssetCard(
                asset.getId(),
                asset.getTitle(),
                asset.getCategoryId(),
                cat == null ? null : cat.getCode(),
                loc == null ? null : loc.getCity(),
                loc == null ? null : loc.getLocality(),
                imageUrl,
                asset.getConditionCode());
    }
}
