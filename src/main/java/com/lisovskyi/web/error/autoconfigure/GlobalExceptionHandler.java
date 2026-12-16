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

import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatusCode;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
        if (ex.getStatus().is5xxServerError()) {
            log.error("Application exception [{}] on path [{}]: ", ex.getCode(), request.getRequestURI(), ex);
        } else {
            log.warn("Application exception [{}]: {}", ex.getCode(), ex.getMessage());
        }
        return problemDetailFactory.create(ex.getStatus(), ex.getCode(), ex.getMessage(), request, null, ex);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Validation failed for request path: {}", request.getRequestURI());

        List<FieldErrorDto> fieldErrors = null;
        if (properties.isIncludeFieldErrors()) {
            // All errors, not just field errors: class-level constraints are global errors.
            fieldErrors = ex.getBindingResult().getAllErrors().stream()
                    .map(this::toFieldError)
                    .toList();
        }

        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Validation failed for one or more fields", request, fieldErrors, ex);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleHandlerMethodValidation(HandlerMethodValidationException ex, HttpServletRequest request) {
        // What the controller returned is not the client's mistake, and its details are not theirs to see.
        if (ex.isForReturnValue()) {
            return internalError(ex, request);
        }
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
                            .code(constraintCode(resolvableError))
                            .build());
                }
            }
            // @Valid arguments are reported separately from constraints on plain parameters.
            for (var beanResult : ex.getBeanResults()) {
                for (var error : beanResult.getAllErrors()) {
                    fieldErrors.add(toFieldError(error));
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
                            .code(violation.getConstraintDescriptor() != null
                                    ? violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName()
                                    : null)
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
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("HTTP method not supported: {}", ex.getMethod());
        ProblemDetail body = problemDetailFactory.create(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", String.format("HTTP method '%s' is not supported for this endpoint", ex.getMethod()), request, null, ex);
        // The headers carry Allow, which a 405 must have.
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(ex.getHeaders()).body(body);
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
    public ResponseEntity<ProblemDetail> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        log.warn("Unsupported media type: {}", ex.getContentType());
        ProblemDetail body = problemDetailFactory.create(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", String.format("Unsupported media type '%s'", ex.getContentType()), request, null, ex);
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).headers(ex.getHeaders()).body(body);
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
        // The message is for the log only: it may describe internals. Use BadRequestException to tell the client why.
        return problemDetailFactory.create(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid request", request, null, ex);
    }

    /** Covers {@code ResponseStatusException}: its headers, title, type and properties are part of the answer. */
    @ExceptionHandler(ErrorResponseException.class)
    public ResponseEntity<ProblemDetail> handleErrorResponseException(ErrorResponseException ex, HttpServletRequest request) {
        ProblemDetail source = ex.getBody();
        ProblemDetail body = withStatus(ex.getStatusCode(), source.getDetail(), ex, request);
        if (source.getTitle() != null) {
            body.setTitle(source.getTitle());
        }
        if (source.getType() != null) {
            body.setType(source.getType());
        }
        if (source.getProperties() != null) {
            source.getProperties().forEach(body::setProperty);
        }
        return ResponseEntity.status(ex.getStatusCode()).headers(ex.getHeaders()).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnhandledException(Exception ex, HttpServletRequest request) {
        // Spring's own web exceptions and ResponseStatusException already carry their status.
        if (ex instanceof ErrorResponse errorResponse) {
            return withStatus(errorResponse.getStatusCode(), errorResponse.getBody().getDetail(), ex, request);
        }
        ResponseStatus annotated = findResponseStatus(ex);
        if (annotated != null) {
            return withStatus(annotated.code(), annotated.reason(), ex, request);
        }
        return internalError(ex, request);
    }

    private ProblemDetail internalError(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on path [{}]: ", request.getRequestURI(), ex);
        return problemDetailFactory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "An unexpected internal server error occurred", request, null, ex);
    }

    /** Like Spring's own resolver: the exception itself first, then whatever caused it. */
    private static ResponseStatus findResponseStatus(Throwable ex) {
        Set<Throwable> seen = new HashSet<>();
        for (Throwable current = ex; current != null && seen.add(current); current = current.getCause()) {
            ResponseStatus annotated = AnnotatedElementUtils.findMergedAnnotation(current.getClass(), ResponseStatus.class);
            if (annotated != null) {
                return annotated;
            }
        }
        return null;
    }


    private ProblemDetail withStatus(HttpStatusCode status, String detail, Exception ex, HttpServletRequest request) {
        if (status.is5xxServerError()) {
            log.error("Request failed on path [{}] with status {}: ", request.getRequestURI(), status.value(), ex);
        } else {
            log.warn("Request failed on path [{}] with status {}: {}", request.getRequestURI(), status.value(), ex.getMessage());
        }
        HttpStatus known = HttpStatus.resolve(status.value());
        String code = known != null ? known.name() : "HTTP_" + status.value();
        return problemDetailFactory.create(status, code, detail, request, null, ex);
    }

    private FieldErrorDto toFieldError(ObjectError error) {
        FieldError fieldError = error instanceof FieldError found ? found : null;
        return FieldErrorDto.builder()
                .field(fieldError != null ? fieldError.getField() : error.getObjectName())
                .rejectedValue(fieldError != null && properties.isIncludeRejectedValues() ? fieldError.getRejectedValue() : null)
                .message(error.getDefaultMessage())
                .code(error.getCode())
                .build();
    }

    /** Spring's message codes look like {@code Min.object.field}; the part before the first dot is the constraint. */
    private static String constraintCode(MessageSourceResolvable error) {
        String[] codes = error.getCodes();
        if (codes == null || codes.length == 0) {
            return null;
        }
        String code = codes[codes.length - 1];
        int dot = code.indexOf('.');
        return dot < 0 ? code : code.substring(0, dot);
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
