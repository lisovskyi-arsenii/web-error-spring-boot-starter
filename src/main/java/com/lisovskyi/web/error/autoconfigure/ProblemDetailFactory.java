package com.lisovskyi.web.error.autoconfigure;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.util.UriUtils;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

public class ProblemDetailFactory {

    private final ErrorProperties errorProperties;

    public ProblemDetailFactory(ErrorProperties properties) {
        this.errorProperties = properties;
    }

    public ProblemDetail create(
            HttpStatusCode status,
            String code,
            String detail,
            HttpServletRequest request,
            Exception ex
    ) {
        return create(status, code, detail, request, null, ex);
    }

    public ProblemDetail create(
            HttpStatusCode status,
            String code,
            String detail,
            HttpServletRequest request,
            List<FieldErrorDto> fieldErrors,
            Exception ex
    ) {
        String safeDetail = (detail != null && !detail.isBlank()) ? detail : status.toString();

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, safeDetail);
        problemDetail.setInstance(instanceOf(request));

        problemDetail.setProperty("code", code);
        problemDetail.setProperty("timestamp", Instant.now());

        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            problemDetail.setProperty("fieldErrors", fieldErrors);
        }

        if (errorProperties.isIncludeStackTrace() && ex != null) {
            StringWriter sw = new StringWriter();
            ex.printStackTrace(new PrintWriter(sw));
            problemDetail.setProperty("stackTrace", sw.toString());
        }

        return problemDetail;
    }

    /** Some containers accept characters that are not allowed in a URI; the answer matters more. */
    private static URI instanceOf(HttpServletRequest request) {
        try {
            return URI.create(request.getRequestURI());
        } catch (IllegalArgumentException notAUri) {
            // Not null: Spring would fill it with URI.create(path) and fail the whole response.
            return URI.create(UriUtils.encodePath(request.getRequestURI(), StandardCharsets.UTF_8));
        }
    }
}
