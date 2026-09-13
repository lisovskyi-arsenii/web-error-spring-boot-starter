package com.lisovskyi.web.error.autoconfigure;

import com.lisovskyi.web.error.autoconfigure.base.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the catch-all {@code @ExceptionHandler(Exception.class)} fallback, so
 * it must be ordered <em>after</em> more specific advice beans such as
 * {@link SecurityExceptionHandler} — otherwise this bean's catch-all would
 * shadow their more specific handlers (see {@link SecurityExceptionHandler}
 * for why).
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ErrorProperties properties;
    private final ProblemDetailFactory problemDetailFactory;

    public GlobalExceptionHandler(ErrorProperties properties, ProblemDetailFactory problemDetailFactory) {
        this.properties = properties;
        this.problemDetailFactory = problemDetailFactory;
    }

    @ExceptionHandler(AppException.class)
    public ProblemDetail handleAppException(AppException ex, HttpServletRequest request) {
        log.warn("Application exception [{}]: {}", ex.getCode(), ex.getMessage());
        return problemDetailFactory.create(ex.getStatus(), ex.getCode(), ex.getMessage(), request, null, ex);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Validation failed for request path: {}", request.getRequestURI());

        List<FieldErrorDto> fieldErrors = null;
        if (properties.isIncludeFieldErrors()) {
            fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                    .map(error -> FieldErrorDto.builder()
                            .field(error.getField())
                            .rejectedValue(properties.isIncludeRejectedValues() ? error.getRejectedValue() : null)
                            .message(error.getDefaultMessage())
                            .build())
                    .toList();
        }

        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Validation failed for one or more fields", request, fieldErrors, ex);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleHandlerMethodValidation(HandlerMethodValidationException ex, HttpServletRequest request) {
        log.warn("Method parameter validation failed for request path: {}", request.getRequestURI());

        List<FieldErrorDto> fieldErrors = null;
        if (properties.isIncludeFieldErrors()) {
            fieldErrors = new ArrayList<>();
            for (var validationResult : ex.getValueResults()) {
                String paramName = resolveParameterName(validationResult.getMethodParameter());
                Object rejectedValue = properties.isIncludeRejectedValues() ? validationResult.getArgument() : null;

                for (var resolvableError : validationResult.getResolvableErrors()) {
                    fieldErrors.add(FieldErrorDto.builder()
                            .field(paramName)
                            .rejectedValue(rejectedValue)
                            .message(resolvableError.getDefaultMessage())
                            .build());
                }
            }
        }

        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Validation failed for one or more fields", request, fieldErrors, ex);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        log.warn("Constraint violation: {}", ex.getMessage());

        List<FieldErrorDto> fieldErrors = null;
        if (properties.isIncludeFieldErrors()) {
            fieldErrors = ex.getConstraintViolations().stream()
                    .map(violation -> FieldErrorDto.builder()
                            .field(violation.getPropertyPath().toString())
                            .rejectedValue(properties.isIncludeRejectedValues() ? violation.getInvalidValue() : null)
                            .message(violation.getMessage())
                            .build())
                    .toList();
        }

        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Validation failed", request, fieldErrors, ex);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn("Malformed JSON request: {}", ex.getMessage());
        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "MALFORMED_JSON", "Malformed JSON request body", request, null, ex);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("HTTP method not supported: {}", ex.getMethod());
        return problemDetailFactory.create(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", String.format("HTTP method '%s' is not supported for this endpoint", ex.getMethod()), request, null, ex);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        log.warn("Method argument type mismatch: parameter '{}'", ex.getName());
        String message = String.format("Parameter '%s' should be of type '%s'", ex.getName(), ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown");
        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "TYPE_MISMATCH", message, request, null, ex);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail handleMissingServletRequestParameterException(MissingServletRequestParameterException ex, HttpServletRequest request) {
        log.warn("Missing request parameter: {}", ex.getParameterName());
        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "MISSING_REQUEST_PARAMETER", String.format("Missing request parameter '%s'", ex.getParameterName()), request, null, ex);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ProblemDetail handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        log.warn("Unsupported media type: {}", ex.getContentType());
        return problemDetailFactory.create(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", String.format("Unsupported media type '%s'", ex.getContentType()), request, null, ex);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException ex, HttpServletRequest request) {
        log.warn("Missing request header: {}", ex.getHeaderName());
        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "MISSING_REQUEST_HEADER",
                String.format("Missing required header '%s'", ex.getHeaderName()), request, null, ex);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResourceFoundException(NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("No resource found on path [{}]: {}", request.getRequestURI(), ex.getMessage());
        return problemDetailFactory.create(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), request, null, ex);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("Illegal argument on path [{}]: {}", request.getRequestURI(), ex.getMessage());
        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage(), request, null, ex);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnhandledException(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on path [{}]: ", request.getRequestURI(), ex);
        return problemDetailFactory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "An unexpected internal server error occurred", request, null, ex);
    }


    private static String resolveParameterName(MethodParameter parameter) {
        RequestParam requestParam = parameter.getParameterAnnotation(RequestParam.class);
        if (requestParam != null && !requestParam.name().isEmpty()) {
            return requestParam.name();
        }

        PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);
        if (pathVariable != null && !pathVariable.name().isEmpty()) {
            return pathVariable.name();
        }

        RequestHeader requestHeader = parameter.getParameterAnnotation(RequestHeader.class);
        if (requestHeader != null && !requestHeader.name().isEmpty()) {
            return requestHeader.name();
        }

        String parameterName = parameter.getParameterName();
        return parameterName != null ? parameterName : "arg" + parameter.getParameterIndex();
    }
}
