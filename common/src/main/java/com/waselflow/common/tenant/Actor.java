package com.waselflow.common.tenant;

import java.util.Objects;
import java.util.UUID;

/**
 * Who performs a write: the tenant and the user subject, both taken from the JWT.
 * Kafka consumers build one from the event's tenant with a technical user id.
 */
public record Actor(UUID tenantId, String userId) {

    public Actor {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(userId, "userId");
    }

    /** The authenticated caller of the current HTTP request. */
    public static Actor current() {
        return new Actor(TenantContext.requireTenantId(), TenantContext.requireUserId());
    }

    /** A background process acting for {@code tenantId} (e.g. an event consumer). */
    public static Actor system(UUID tenantId, String processName) {
        return new Actor(tenantId, "system:" + processName);
    }
}
