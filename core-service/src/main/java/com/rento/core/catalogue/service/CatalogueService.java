package com.rento.core.catalogue.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.core.api.ApiError;
import com.rento.core.api.ApiException;
import com.rento.core.api.PageResponse;
import com.rento.core.catalogue.api.CatalogueDtos;
import com.rento.core.catalogue.domain.Asset;
import com.rento.core.catalogue.domain.AssetAttributeValue;
import com.rento.core.catalogue.domain.AssetImage;
import com.rento.core.catalogue.domain.AssetLocation;
import com.rento.core.catalogue.domain.AssetModerationDecision;
import com.rento.core.catalogue.domain.AssetStatus;
import com.rento.core.catalogue.domain.AttributeValueType;
import com.rento.core.catalogue.domain.AuditLog;
import com.rento.core.catalogue.domain.Category;
import com.rento.core.catalogue.domain.CategoryAttribute;
import com.rento.core.catalogue.domain.CategoryStatus;
import com.rento.core.catalogue.repo.AssetAttributeValueRepository;
import com.rento.core.catalogue.repo.AssetImageRepository;
import com.rento.core.catalogue.repo.AssetLocationRepository;
import com.rento.core.catalogue.repo.AssetRepository;
import com.rento.core.catalogue.repo.AuditLogRepository;
import com.rento.core.catalogue.repo.CategoryAttributeRepository;
import com.rento.core.catalogue.repo.CategoryRepository;
import com.rento.core.security.AuthenticatedUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CatalogueService {

    private final CategoryRepository categoryRepository;
    private final CategoryAttributeRepository attributeRepository;
    private final AssetRepository assetRepository;
    private final AssetAttributeValueRepository valueRepository;
    private final AssetLocationRepository locationRepository;
    private final AssetImageRepository imageRepository;
    private final AuditLogRepository auditLogRepository;
    private final AssetImageStorage imageStorage;
    private final ObjectMapper objectMapper;
    private final int maxImagesPerAsset;

    public CatalogueService(
            CategoryRepository categoryRepository,
            CategoryAttributeRepository attributeRepository,
            AssetRepository assetRepository,
            AssetAttributeValueRepository valueRepository,
            AssetLocationRepository locationRepository,
            AssetImageRepository imageRepository,
            AuditLogRepository auditLogRepository,
            AssetImageStorage imageStorage,
            ObjectMapper objectMapper,
            @Value("${rento.uploads.max-images-per-asset:8}") int maxImagesPerAsset) {
        this.categoryRepository = categoryRepository;
        this.attributeRepository = attributeRepository;
        this.assetRepository = assetRepository;
        this.valueRepository = valueRepository;
        this.locationRepository = locationRepository;
        this.imageRepository = imageRepository;
        this.auditLogRepository = auditLogRepository;
        this.imageStorage = imageStorage;
        this.objectMapper = objectMapper;
        this.maxImagesPerAsset = maxImagesPerAsset;
    }

    @Transactional(readOnly = true)
    public List<CatalogueDtos.CategoryResponse> listCategories(boolean activeOnly) {
        List<Category> categories = activeOnly
                ? categoryRepository.findByStatusOrderByNameAsc(CategoryStatus.ACTIVE)
                : categoryRepository.findAll();
        return categories.stream().map(c -> toCategoryResponse(c, false)).toList();
    }

    @Transactional(readOnly = true)
    public CatalogueDtos.CategoryResponse getCategory(String id) {
        return toCategoryResponse(findCategory(id), true);
    }

    @Transactional
    public CatalogueDtos.CategoryResponse createCategory(
            AuthenticatedUser admin, CatalogueDtos.CreateCategoryRequest request, String traceId) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (categoryRepository.existsByCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "CATEGORY_EXISTS", "Category code already exists");
        }
        Category saved = categoryRepository.save(new Category(
                code, request.name().trim(), request.description(),
                toJson(request.allowedUnits()), request.eligibilityNote()));
        auditLogRepository.save(new AuditLog(admin.id(), "CATEGORY_CREATED", saved.getId(), null, traceId, null));
        return toCategoryResponse(saved, true);
    }

    @Transactional
    public CatalogueDtos.CategoryResponse updateCategory(
            AuthenticatedUser admin, String id, CatalogueDtos.UpdateCategoryRequest request, String traceId) {
        Category category = findCategory(id);
        checkVersion(category.getVersion(), request.version());
        category.setName(request.name().trim());
        category.setDescription(request.description());
        category.setStatus(request.status());
        Category saved = categoryRepository.save(category);
        auditLogRepository.save(new AuditLog(admin.id(), "CATEGORY_UPDATED", saved.getId(), null, traceId, null));
        return toCategoryResponse(saved, true);
    }

    @Transactional
    public CatalogueDtos.AttributeResponse addAttribute(
            AuthenticatedUser admin, String categoryId, CatalogueDtos.CreateAttributeRequest request, String traceId) {
        Category category = findCategory(categoryId);
        String code = request.code().trim().toLowerCase(Locale.ROOT);
        if (attributeRepository.existsByCategoryIdAndCodeIgnoreCase(categoryId, code)) {
            throw new ApiException(HttpStatus.CONFLICT, "ATTRIBUTE_EXISTS",
                    "Attribute code already exists in this category");
        }
        String constraints = toJson(request.constraints() == null ? Map.of() : request.constraints());
        CategoryAttribute saved = attributeRepository.save(new CategoryAttribute(
                categoryId, code, request.name().trim(), request.valueType(),
                request.required(), request.searchable(), constraints, request.position()));
        category.bumpSchemaVersion();
        categoryRepository.save(category);
        auditLogRepository.save(new AuditLog(admin.id(), "ATTRIBUTE_ADDED", saved.getId(), null, traceId, null));
        return toAttributeResponse(saved);
    }

    @Transactional
    public CatalogueDtos.AssetResponse createAsset(AuthenticatedUser actor, CatalogueDtos.CreateAssetRequest request) {
        Category category = findCategory(request.categoryId());
        if (category.getStatus() != CategoryStatus.ACTIVE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "CATEGORY_INACTIVE", "Category is not active");
        }
        Asset saved = assetRepository.save(new Asset(
                actor.id(), category.getId(), category.getSchemaVersion(),
                request.title().trim(), request.description().trim(),
                request.conditionCode(), request.replacementValue()));
        return toAssetResponse(saved, category, true);
    }

    @Transactional
    public CatalogueDtos.AssetResponse updateAsset(
            AuthenticatedUser actor, String assetId, CatalogueDtos.UpdateAssetRequest request) {
        Asset asset = findAsset(assetId);
        requireOwner(actor, asset);
        checkVersion(asset.getVersion(), request.version());
        if (asset.getStatus() == AssetStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Archived assets cannot be edited");
        }
        Category category = findCategory(asset.getCategoryId());
        asset.setTitle(request.title().trim());
        asset.setDescription(request.description().trim());
        asset.setConditionCode(request.conditionCode());
        asset.setReplacementValue(request.replacementValue());
        asset.setCategoryVersion(category.getSchemaVersion());

        if (request.attributeValues() != null) {
            saveAttributeValues(asset, category, request.attributeValues());
        }
        if (asset.getStatus() == AssetStatus.PUBLISHED) {
            asset.setStatus(AssetStatus.PENDING_REVIEW);
        } else if (asset.getStatus() == AssetStatus.REJECTED) {
            asset.setStatus(AssetStatus.DRAFT);
        }
        Asset saved = assetRepository.save(asset);
        return toAssetResponse(saved, category, true);
    }

    @Transactional
    public CatalogueDtos.LocationResponse upsertLocation(
            AuthenticatedUser actor, String assetId, CatalogueDtos.LocationRequest request) {
        Asset asset = findAsset(assetId);
        requireOwner(actor, asset);
        AssetLocation loc = locationRepository.findById(assetId).orElse(null);
        if (loc == null) {
            loc = new AssetLocation(assetId, request.city().trim(), request.locality().trim(),
                    request.state().trim(), request.postalCode().trim(), request.pickupAddress().trim(),
                    request.publicLat(), request.publicLng());
        } else {
            loc.update(request.city().trim(), request.locality().trim(), request.state().trim(),
                    request.postalCode().trim(), request.pickupAddress().trim(),
                    request.publicLat(), request.publicLng());
        }
        if (asset.getStatus() == AssetStatus.PUBLISHED) {
            asset.setStatus(AssetStatus.PENDING_REVIEW);
            assetRepository.save(asset);
        }
        return toLocationResponse(locationRepository.save(loc), true);
    }

    @Transactional
    public CatalogueDtos.AssetImageResponse uploadImage(
            AuthenticatedUser actor, String assetId, MultipartFile file, String altText) {
        Asset asset = findAsset(assetId);
        requireOwner(actor, asset);
        long count = imageRepository.countByAssetId(assetId);
        if (count >= maxImagesPerAsset) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MAX_IMAGES_REACHED",
                    "An asset can have at most " + maxImagesPerAsset + " images");
        }
        AssetImageStorage.StoredObject stored = imageStorage.store(file);
        AssetImage saved = imageRepository.save(new AssetImage(
                assetId, stored.objectKey(), stored.mimeType(), stored.bytes(), (int) count, altText));
        if (asset.getStatus() == AssetStatus.PUBLISHED) {
            asset.setStatus(AssetStatus.PENDING_REVIEW);
            assetRepository.save(asset);
        }
        return toImageResponse(saved);
    }

    @Transactional
    public void deleteImage(AuthenticatedUser actor, String assetId, String imageId) {
        Asset asset = findAsset(assetId);
        requireOwner(actor, asset);
        AssetImage image = imageRepository.findByIdAndAssetId(imageId, assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found"));
        imageRepository.delete(image);
        imageStorage.deleteQuietly(image.getObjectKey());
    }

    @Transactional(readOnly = true)
    public ImagePayload loadImage(AuthenticatedUser actor, String assetId, String imageId) {
        Asset asset = findAsset(assetId);
        enforceVisibility(actor, asset);
        AssetImage image = imageRepository.findByIdAndAssetId(imageId, assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found"));
        return new ImagePayload(imageStorage.load(image.getObjectKey()), image.getMimeType());
    }

    @Transactional
    public CatalogueDtos.AssetResponse submitForReview(
            AuthenticatedUser actor, String assetId, CatalogueDtos.VersionRequest request) {
        Asset asset = findAsset(assetId);
        requireOwner(actor, asset);
        checkVersion(asset.getVersion(), request.version());
        if (asset.getStatus() != AssetStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "Only DRAFT assets can be submitted for review");
        }
        Category category = findCategory(asset.getCategoryId());
        validateRequiredAttributes(asset.getId(), category.getId());
        asset.setStatus(AssetStatus.PENDING_REVIEW);
        asset.setModerationReason(null);
        return toAssetResponse(assetRepository.save(asset), category, true);
    }

    @Transactional
    public CatalogueDtos.AssetResponse transitionOwnerStatus(
            AuthenticatedUser actor, String assetId, AssetStatus target, CatalogueDtos.VersionRequest request) {
        Asset asset = findAsset(assetId);
        requireOwner(actor, asset);
        checkVersion(asset.getVersion(), request.version());
        boolean allowed = switch (target) {
            case PAUSED -> asset.getStatus() == AssetStatus.PUBLISHED;
            case PUBLISHED -> asset.getStatus() == AssetStatus.PAUSED;
            case ARCHIVED -> asset.getStatus() == AssetStatus.PUBLISHED || asset.getStatus() == AssetStatus.PAUSED;
            default -> false;
        };
        if (!allowed) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "Cannot transition from " + asset.getStatus() + " to " + target);
        }
        asset.setStatus(target);
        return toAssetResponse(assetRepository.save(asset), findCategory(asset.getCategoryId()), true);
    }

    @Transactional(readOnly = true)
    public PageResponse<CatalogueDtos.AssetResponse> listMine(
            AuthenticatedUser actor, AssetStatus status, Pageable pageable) {
        Pageable safe = boundPageable(pageable);
        Page<Asset> page = status != null
                ? assetRepository.findByOwnerIdAndStatusOrderByCreatedAtDesc(actor.id(), status, safe)
                : assetRepository.findByOwnerIdOrderByCreatedAtDesc(actor.id(), safe);
        return PageResponse.from(page.map(a -> toAssetResponse(a, findCategory(a.getCategoryId()), true)));
    }

    @Transactional(readOnly = true)
    public PageResponse<CatalogueDtos.AssetResponse> listAdminAssets(AssetStatus status, Pageable pageable) {
        Pageable safe = boundPageable(pageable);
        Page<Asset> page = status != null
                ? assetRepository.findByStatusOrderByCreatedAtDesc(status, safe)
                : assetRepository.findAll(safe);
        return PageResponse.from(page.map(a -> toAssetResponse(a, findCategory(a.getCategoryId()), true)));
    }

    @Transactional(readOnly = true)
    public CatalogueDtos.AssetResponse getAsset(AuthenticatedUser actor, String assetId) {
        Asset asset = findAsset(assetId);
        boolean privileged = canSeePrivate(actor, asset);
        if (asset.getStatus() != AssetStatus.PUBLISHED && !privileged) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found");
        }
        return toAssetResponse(asset, findCategory(asset.getCategoryId()), privileged);
    }

    @Transactional
    public CatalogueDtos.AssetResponse adminDecision(
            AuthenticatedUser admin, String assetId, CatalogueDtos.AssetDecisionRequest request, String traceId) {
        Asset asset = findAsset(assetId);
        checkVersion(asset.getVersion(), request.version());
        AssetModerationDecision d = request.decision();
        AssetStatus next = switch (d) {
            case APPROVE -> {
                if (asset.getStatus() != AssetStatus.PENDING_REVIEW) {
                    throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                            "Only PENDING_REVIEW assets can be approved");
                }
                yield AssetStatus.PUBLISHED;
            }
            case REJECT -> {
                if (asset.getStatus() != AssetStatus.PENDING_REVIEW) {
                    throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                            "Only PENDING_REVIEW assets can be rejected");
                }
                yield AssetStatus.REJECTED;
            }
            case SUSPEND -> AssetStatus.SUSPENDED;
            case RELEASE -> {
                if (asset.getStatus() != AssetStatus.SUSPENDED) {
                    throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                            "Only SUSPENDED assets can be released");
                }
                yield AssetStatus.PAUSED;
            }
        };
        asset.setStatus(next);
        asset.setModerationReason(request.reason());
        Asset saved = assetRepository.save(asset);
        auditLogRepository.save(new AuditLog(
                admin.id(), "ASSET_" + d.name(), saved.getId(), request.reason(), traceId, null));
        return toAssetResponse(saved, findCategory(saved.getCategoryId()), true);
    }

    private void saveAttributeValues(
            Asset asset, Category category, List<CatalogueDtos.AttributeValueInput> inputs) {
        Map<String, CategoryAttribute> defs = attributeRepository
                .findByCategoryIdOrderByPositionAsc(category.getId())
                .stream().collect(Collectors.toMap(CategoryAttribute::getId, Function.identity()));

        for (CatalogueDtos.AttributeValueInput input : inputs) {
            CategoryAttribute def = defs.get(input.attributeId());
            if (def == null || !def.isActive()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ATTRIBUTE",
                        "Attribute does not belong to asset category: " + input.attributeId());
            }
            AssetAttributeValue av = valueRepository
                    .findByAssetIdAndAttributeId(asset.getId(), def.getId())
                    .orElseGet(() -> new AssetAttributeValue(asset.getId(), def.getId()));
            applyTypedValue(av, def, input.value());
            valueRepository.save(av);
        }
    }

    private void applyTypedValue(AssetAttributeValue av, CategoryAttribute def, Object raw) {
        if (raw == null) {
            av.clearValues();
            return;
        }
        JsonNode constraints = parseJson(def.getConstraintsJson());
        try {
            switch (def.getValueType()) {
                case STRING -> {
                    String s = String.valueOf(raw);
                    if (constraints.has("maxLength") && s.length() > constraints.get("maxLength").asInt()) {
                        throw validationError(def.getCode(), "Exceeds maximum length");
                    }
                    av.setStringValue(s);
                }
                case INTEGER -> {
                    BigDecimal n = new BigDecimal(String.valueOf(raw));
                    if (n.stripTrailingZeros().scale() > 0) {
                        throw validationError(def.getCode(), "Must be an integer");
                    }
                    checkNumericBounds(def.getCode(), n, constraints);
                    av.setNumberValue(n);
                }
                case DECIMAL -> {
                    BigDecimal n = new BigDecimal(String.valueOf(raw));
                    checkNumericBounds(def.getCode(), n, constraints);
                    av.setNumberValue(n);
                }
                case BOOLEAN -> {
                    if (!(raw instanceof Boolean b)) {
                        throw validationError(def.getCode(), "Must be a boolean");
                    }
                    av.setBooleanValue(b);
                }
                case DATE -> av.setDateValue(LocalDate.parse(String.valueOf(raw)));
                case ENUM -> {
                    String s = String.valueOf(raw);
                    Set<String> allowed = allowedOptions(constraints);
                    if (!allowed.isEmpty() && !allowed.contains(s)) {
                        throw validationError(def.getCode(), "Value must be one of " + allowed);
                    }
                    av.setStringValue(s);
                }
                case MULTI_ENUM -> av.setJsonValue(toJson(raw));
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw validationError(def.getCode(), "Invalid value for type " + def.getValueType());
        }
    }

    private void checkNumericBounds(String field, BigDecimal val, JsonNode constraints) {
        if (constraints.has("min") && val.compareTo(constraints.get("min").decimalValue()) < 0) {
            throw validationError(field, "Must be >= " + constraints.get("min").asText());
        }
        if (constraints.has("max") && val.compareTo(constraints.get("max").decimalValue()) > 0) {
            throw validationError(field, "Must be <= " + constraints.get("max").asText());
        }
    }

    private Set<String> allowedOptions(JsonNode constraints) {
        if (!constraints.has("options") || !constraints.get("options").isArray()) {
            return Set.of();
        }
        java.util.HashSet<String> out = new java.util.HashSet<>();
        constraints.get("options").forEach(n -> out.add(n.asText()));
        return out;
    }

    private void validateRequiredAttributes(String assetId, String categoryId) {
        List<CategoryAttribute> required = attributeRepository.findByCategoryIdOrderByPositionAsc(categoryId)
                .stream().filter(a -> a.isActive() && a.isRequired()).toList();
        Set<String> present = valueRepository.findByAssetId(assetId).stream()
                .map(AssetAttributeValue::getAttributeId).collect(Collectors.toSet());
        List<ApiError.FieldViolation> missing = required.stream()
                .filter(a -> !present.contains(a.getId()))
                .map(a -> new ApiError.FieldViolation(a.getCode(), "Required attribute is missing"))
                .toList();
        if (!missing.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MISSING_REQUIRED_ATTRIBUTES",
                    "Required category attributes are missing", missing);
        }
    }

    private Category findCategory(String id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Category not found"));
    }

    private Asset findAsset(String id) {
        return assetRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found"));
    }

    private void requireOwner(AuthenticatedUser actor, Asset asset) {
        if (!asset.getOwnerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not own this asset");
        }
    }

    private boolean canSeePrivate(AuthenticatedUser actor, Asset asset) {
        return actor != null && (actor.hasRole("ADMIN") || asset.getOwnerId().equals(actor.id()));
    }

    private void enforceVisibility(AuthenticatedUser actor, Asset asset) {
        if (asset.getStatus() != AssetStatus.PUBLISHED && !canSeePrivate(actor, asset)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ASSET_NOT_FOUND", "Asset not found");
        }
    }

    private void checkVersion(Long actual, Long expected) {
        if (!actual.equals(expected)) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "Record was modified concurrently; please reload and retry");
        }
    }

    private ApiException validationError(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message,
                List.of(new ApiError.FieldViolation(field, message)));
    }

    private CatalogueDtos.CategoryResponse toCategoryResponse(Category c, boolean includeAttributes) {
        List<CatalogueDtos.AttributeResponse> attrs = includeAttributes
                ? attributeRepository.findByCategoryIdOrderByPositionAsc(c.getId()).stream()
                        .map(this::toAttributeResponse).toList()
                : List.of();
        return new CatalogueDtos.CategoryResponse(
                c.getId(), c.getCode(), c.getName(), c.getDescription(), c.getStatus(),
                c.getSchemaVersion(), c.getAllowedUnits(), c.getEligibilityNote(), c.getVersion(), attrs);
    }

    private CatalogueDtos.AttributeResponse toAttributeResponse(CategoryAttribute a) {
        return new CatalogueDtos.AttributeResponse(
                a.getId(), a.getCode(), a.getName(), a.getValueType(), a.isRequired(),
                a.isSearchable(), a.isActive(), a.getConstraintsJson(), a.getPosition(), a.getVersion());
    }

    private CatalogueDtos.AssetResponse toAssetResponse(Asset a, Category category, boolean includePrivate) {
        Map<String, CategoryAttribute> defs = attributeRepository
                .findByCategoryIdOrderByPositionAsc(category.getId())
                .stream().collect(Collectors.toMap(CategoryAttribute::getId, Function.identity()));
        List<CatalogueDtos.AssetAttributeValueResponse> vals = valueRepository.findByAssetId(a.getId()).stream()
                .map(v -> {
                    CategoryAttribute def = defs.get(v.getAttributeId());
                    Object val = switch (def.getValueType()) {
                        case STRING, ENUM -> v.getStringValue();
                        case INTEGER, DECIMAL -> v.getNumberValue();
                        case BOOLEAN -> v.getBooleanValue();
                        case DATE -> v.getDateValue();
                        case MULTI_ENUM -> v.getJsonValue();
                    };
                    return new CatalogueDtos.AssetAttributeValueResponse(v.getAttributeId(), def.getCode(), val);
                }).toList();
        CatalogueDtos.LocationResponse loc = locationRepository.findById(a.getId())
                .map(l -> toLocationResponse(l, includePrivate)).orElse(null);
        List<CatalogueDtos.AssetImageResponse> images = imageRepository.findByAssetIdOrderByPositionAsc(a.getId())
                .stream().map(this::toImageResponse).toList();
        return new CatalogueDtos.AssetResponse(
                a.getId(), a.getOwnerId(), a.getCategoryId(), category.getCode(), a.getCategoryVersion(),
                a.getTitle(), a.getDescription(), a.getConditionCode(),
                a.getReplacementValue().toPlainString(), a.getStatus(),
                includePrivate ? a.getModerationReason() : null, a.getVersion(), loc, vals, images,
                a.getCreatedAt(), a.getUpdatedAt());
    }

    private CatalogueDtos.LocationResponse toLocationResponse(AssetLocation l, boolean includePrivate) {
        return new CatalogueDtos.LocationResponse(
                l.getCity(), l.getLocality(), l.getState(), l.getPostalCode(),
                includePrivate ? l.getPickupAddress() : null, l.getPublicLat(), l.getPublicLng());
    }

    private CatalogueDtos.AssetImageResponse toImageResponse(AssetImage img) {
        return new CatalogueDtos.AssetImageResponse(
                img.getId(), "/api/v1/assets/" + img.getAssetId() + "/images/" + img.getId(),
                img.getMimeType(), img.getBytes(), img.getPosition(), img.getAltText());
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Failed to serialize JSON", ex);
        }
    }

    private JsonNode parseJson(String json) {
        try {
            return objectMapper.readTree(json == null ? "{}" : json);
        } catch (Exception ex) {
            return objectMapper.createObjectNode();
        }
    }

    private Pageable boundPageable(Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        return PageRequest.of(Math.max(pageable.getPageNumber(), 0), size);
    }

    public record ImagePayload(byte[] content, String mimeType) {
    }
}
