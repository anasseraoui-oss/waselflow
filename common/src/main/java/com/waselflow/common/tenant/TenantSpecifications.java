package com.waselflow.common.tenant;

import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Starting point for every dynamic query: entities are expected to map the tenant column to an
 * attribute named {@code tenantId}. Build filters with {@code ofTenant(t).and(...)}.
 */
public final class TenantSpecifications {

    private TenantSpecifications() {
    }

    public static <T> Specification<T> ofTenant(UUID tenantId) {
        Objects.requireNonNull(tenantId, "tenantId");
        return (root, query, cb) -> cb.equal(root.get("tenantId"), tenantId);
    }

    /** Case-insensitive "contains" pattern for LIKE, with LIKE wildcards escaped (escape char '\'). */
    public static String containsPattern(String text) {
        String escaped = text.trim().toLowerCase(java.util.Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
