package com.waselflow.common.error;

import java.util.UUID;

/**
 * The resource does not exist <em>for the caller's tenant</em>. Resources of other tenants are
 * reported exactly like missing ones, so their existence is never leaked. HTTP 404.
 */
public class NotFoundException extends RuntimeException {

    private final String resource;

    public NotFoundException(String resource, UUID id) {
        super(resource + " " + id + " was not found");
        this.resource = resource;
    }

    public String resource() {
        return resource;
    }
}
