package com.waselflow.common.web;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.error.ConflictException;
import com.waselflow.common.error.NotFoundException;
import com.waselflow.common.tenant.TenantRequiredException;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Maps every error to RFC 7807 {@code application/problem+json} with a stable {@code code}.
 * Validation errors add {@code errors: [{field, message}]}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e, NativeWebRequest request) {
        return withInstance(Problems.of(HttpStatus.NOT_FOUND, "not_found", e.getMessage()), request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail businessRule(BusinessRuleException e, NativeWebRequest request) {
        return withInstance(Problems.of(HttpStatus.UNPROCESSABLE_ENTITY, e.code(), e.getMessage()), request);
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException e, NativeWebRequest request) {
        return withInstance(Problems.of(HttpStatus.CONFLICT, e.code(), e.getMessage()), request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail optimisticLock(OptimisticLockingFailureException e, NativeWebRequest request) {
        return withInstance(Problems.of(HttpStatus.CONFLICT, "concurrent_modification",
                "The resource was modified by someone else; reload and retry"), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail dataIntegrity(DataIntegrityViolationException e, NativeWebRequest request) {
        log.info("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
        return withInstance(Problems.of(HttpStatus.CONFLICT, "data_integrity",
                "The request conflicts with existing data"), request);
    }

    @ExceptionHandler({AccessDeniedException.class, TenantRequiredException.class})
    ProblemDetail forbidden(RuntimeException e, NativeWebRequest request) {
        return withInstance(Problems.of(HttpStatus.FORBIDDEN, "forbidden",
                "You are not allowed to perform this action"), request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail constraintViolation(ConstraintViolationException e, NativeWebRequest request) {
        ProblemDetail problem = Problems.of(HttpStatus.BAD_REQUEST, "validation_failed", "Request validation failed");
        problem.setProperty("errors", e.getConstraintViolations().stream()
                .map(v -> Map.of("field", lastNode(v.getPropertyPath().toString()), "message", v.getMessage()))
                .toList());
        return withInstance(problem, request);
    }

    @ExceptionHandler(PropertyReferenceException.class)
    ProblemDetail badSort(PropertyReferenceException e, NativeWebRequest request) {
        return withInstance(Problems.of(HttpStatus.BAD_REQUEST, "invalid_sort",
                "Unknown sort property: " + e.getPropertyName()), request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e, NativeWebRequest request) {
        log.error("Unexpected error", e);
        return withInstance(Problems.of(HttpStatus.INTERNAL_SERVER_ERROR, "internal_error",
                "An unexpected error occurred"), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problem = Problems.of(HttpStatus.BAD_REQUEST, "validation_failed", "Request validation failed");
        List<Map<String, String>> errors = ex.getBindingResult().getAllErrors().stream()
                .map(error -> Map.of(
                        "field", error instanceof FieldError fe ? fe.getField() : error.getObjectName(),
                        "message", String.valueOf(error.getDefaultMessage())))
                .toList();
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, withInstance(problem, request), headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                            HttpHeaders headers, HttpStatusCode status,
                                                                            WebRequest request) {
        ProblemDetail problem = Problems.of(HttpStatus.BAD_REQUEST, "validation_failed", "Request validation failed");
        problem.setProperty("errors", ex.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream().map(err -> Map.of(
                        "field", String.valueOf(r.getMethodParameter().getParameterName()),
                        "message", String.valueOf(err.getDefaultMessage()))))
                .toList());
        return handleExceptionInternal(ex, withInstance(problem, request), headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Gives framework-produced problems (400 malformed JSON, 405, ...) the same {@code code}/type shape. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(@Nullable Object body, HttpHeaders headers,
                                                          HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem && problem.getProperties() == null) {
            HttpStatus status = HttpStatus.resolve(statusCode.value());
            String code = status == null ? "error" : status.name().toLowerCase(Locale.ROOT);
            problem.setType(URI.create("urn:problem:waselflow:" + code));
            problem.setProperty(Problems.CODE_PROPERTY, code);
            withInstance(problem, request);
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private static ProblemDetail withInstance(ProblemDetail problem, WebRequest request) {
        if (request instanceof ServletWebRequest servlet) {
            problem.setInstance(URI.create(servlet.getRequest().getRequestURI()));
        }
        return problem;
    }

    private static String lastNode(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? path : path.substring(dot + 1);
    }
}
