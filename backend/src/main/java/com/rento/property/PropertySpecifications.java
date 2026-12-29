package com.rento.property;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

final class PropertySpecifications {

    private PropertySpecifications() {
    }

    static Specification<Property> matching(
            PropertySearchCriteria criteria,
            PropertyStatus requiredStatus,
            Long requiredOwnerId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (requiredStatus != null) {
                predicates.add(cb.equal(root.get("status"), requiredStatus));
            }
            if (requiredOwnerId != null) {
                predicates.add(cb.equal(root.get("ownerId"), requiredOwnerId));
            }
            if (criteria != null) {
                if (StringUtils.hasText(criteria.city())) {
                    predicates.add(cb.equal(
                            cb.lower(root.get("city")),
                            criteria.city().trim().toLowerCase(Locale.ROOT)));
                }
                if (criteria.type() != null) {
                    predicates.add(cb.equal(root.get("type"), criteria.type()));
                }
                if (criteria.bedrooms() != null) {
                    predicates.add(cb.equal(root.get("bedrooms"), criteria.bedrooms()));
                }
                if (criteria.minRent() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("monthlyRent"), criteria.minRent()));
                }
                if (criteria.maxRent() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("monthlyRent"), criteria.maxRent()));
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
