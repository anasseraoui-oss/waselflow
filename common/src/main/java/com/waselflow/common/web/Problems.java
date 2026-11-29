package com.waselflow.common.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Builds RFC 7807 problem details in one consistent shape:
 * {@code type = urn:problem:waselflow:<code>}, {@code title}, {@code status}, {@code detail},
 * plus a machine-readable {@code code} property that clients and translations key on.
 */
public final class Problems {

    public static final String CODE_PROPERTY = "code";
    private static final String TYPE_PREFIX = "urn:problem:waselflow:";

    private Problems() {
    }

    public static ProblemDetail of(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(TYPE_PREFIX + code));
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty(CODE_PROPERTY, code);
        return problem;
    }
}
