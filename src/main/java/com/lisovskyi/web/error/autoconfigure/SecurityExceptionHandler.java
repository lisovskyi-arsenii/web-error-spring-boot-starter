package com.lisovskyi.web.error.autoconfigure;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Handles Spring Security exceptions ({@link AccessDeniedException} — which
 * also covers the newer {@link org.springframework.security.authorization.AuthorizationDeniedException},
 * a subtype since Spring Security 6 — and {@link AuthenticationException}) and
 * maps them to structured {@link ProblemDetail} objects.
 * <p>
 * This class is only registered as a bean when Spring Security is present
 * on the classpath (see {@link WebErrorAutoConfiguration}).
 * <p>
 * {@code @Order(HIGHEST_PRECEDENCE)}: {@code ExceptionHandlerExceptionResolver}
 * picks the first {@code @ControllerAdvice} bean (by order, ties broken by
 * registration order) that declares <em>any</em> applicable {@code @ExceptionHandler}
 * method — it does not search all advice beans for the most specific match.
 * Without an explicit order this bean ties with {@link GlobalExceptionHandler},
 * whose catch-all {@code @ExceptionHandler(Exception.class)} would then win
 * for every security exception (registered first in {@link WebErrorAutoConfiguration}),
 * turning 401/403s into 500s. This must stay ordered before {@link GlobalExceptionHandler}.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(SecurityExceptionHandler.class);

    private final ProblemDetailFactory problemDetailFactory;

    public SecurityExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = problemDetailFactory;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied on path [{}]: {}", request.getRequestURI(), ex.getMessage());
        return problemDetailFactory.create(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied", request, ex);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        log.warn("Authentication failed on path [{}]: {}", request.getRequestURI(), ex.getMessage());
        return problemDetailFactory.create(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required", request, ex);
    }
}
