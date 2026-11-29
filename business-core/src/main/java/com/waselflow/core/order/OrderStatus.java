package com.waselflow.core.order;

/**
 * Sales order lifecycle.
 *
 * <pre>
 * DRAFT --confirm--> CONFIRMED --fulfill--> FULFILLED
 *   |                    |
 *   +------cancel--------+--> CANCELLED
 * </pre>
 * Only DRAFT orders can be edited. FULFILLED and CANCELLED are final.
 */
public enum OrderStatus {
    DRAFT,
    CONFIRMED,
    FULFILLED,
    CANCELLED
}
