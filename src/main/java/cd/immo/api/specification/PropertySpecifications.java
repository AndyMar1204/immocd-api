package cd.immo.api.specification;

import cd.immo.api.dto.PropertySearchCriteria;
import cd.immo.api.entity.Property;
import cd.immo.api.enums.PropertyStatus;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Filtres dynamiques pour la recherche d'annonces. */
public final class PropertySpecifications {

    private PropertySpecifications() {
    }

    public static Specification<Property> hasStatus(PropertyStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    /** Annonces mises en ligne après cette date (alertes de recherche). */
    public static Specification<Property> publishedAfter(LocalDateTime since) {
        return (root, query, cb) -> since == null ? null : cb.greaterThan(root.get("publishedAt"), since);
    }

    public static Specification<Property> hasId(Long id) {
        return (root, query, cb) -> cb.equal(root.get("id"), id);
    }

    public static Specification<Property> ownedBy(Long ownerId) {
        return (root, query, cb) -> cb.equal(root.get("owner").get("id"), ownerId);
    }

    public static Specification<Property> withCriteria(PropertySearchCriteria c) {
        return (root, query, cb) -> {
            if (c == null) {
                return null;
            }
            List<Predicate> predicates = new ArrayList<>();
            Path<Object> address = root.get("address");

            if (hasText(c.keyword())) {
                String like = "%" + escapeLike(c.keyword().trim().toLowerCase()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like, '\\'),
                        cb.like(cb.lower(root.get("description")), like, '\\')));
            }
            if (c.propertyType() != null) {
                predicates.add(cb.equal(root.get("propertyType"), c.propertyType()));
            }
            if (c.transactionType() != null) {
                predicates.add(cb.equal(root.get("transactionType"), c.transactionType()));
            }
            if (c.currency() != null) {
                predicates.add(cb.equal(root.get("currency"), c.currency()));
            }
            if (hasText(c.province())) {
                Expression<String> province = address.get("province");
                predicates.add(cb.equal(cb.lower(province), c.province().trim().toLowerCase()));
            }
            if (hasText(c.city())) {
                Expression<String> city = address.get("city");
                predicates.add(cb.equal(cb.lower(city), c.city().trim().toLowerCase()));
            }
            if (hasText(c.commune())) {
                Expression<String> commune = address.get("commune");
                predicates.add(cb.equal(cb.lower(commune), c.commune().trim().toLowerCase()));
            }
            if (hasText(c.neighborhood())) {
                Expression<String> neighborhood = address.get("neighborhood");
                predicates.add(cb.equal(cb.lower(neighborhood), c.neighborhood().trim().toLowerCase()));
            }
            Expression<BigDecimal> price = root.get("price");
            if (c.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(price, c.minPrice()));
            }
            if (c.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(price, c.maxPrice()));
            }
            if (c.minBedrooms() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<Integer>get("bedrooms"), c.minBedrooms()));
            }
            if (c.minSurface() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<Double>get("surfaceArea"), c.minSurface()));
            }
            if (c.maxSurface() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<Double>get("surfaceArea"), c.maxSurface()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
