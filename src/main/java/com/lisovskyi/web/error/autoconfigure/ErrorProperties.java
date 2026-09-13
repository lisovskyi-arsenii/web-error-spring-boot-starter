package com.lisovskyi.web.error.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.web.error")
public class ErrorProperties {
    /**
     * Whether the global exception handler is enabled.
     */
    private boolean enabled = true;

    /**
     * Whether to include stack traces in error responses.
     * <strong>Keep false in production</strong> — stack traces may expose
     * internal implementation details to clients.
     */
    private boolean includeStackTrace = false;

    /**
     * Whether to include field-level validation errors for {@code @Valid} objects.
     */
    private boolean includeFieldErrors = true;

    /**
     * Whether to include the rejected (user-supplied) value in field validation errors.
     * Disable this if any validated fields may carry sensitive data (passwords, tokens, etc.).
     */
    private boolean includeRejectedValues = false;


    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isIncludeStackTrace() {
        return includeStackTrace;
    }

    public void setIncludeStackTrace(boolean includeStackTrace) {
        this.includeStackTrace = includeStackTrace;
    }

    public boolean isIncludeFieldErrors() {
        return includeFieldErrors;
    }

    public void setIncludeFieldErrors(boolean includeFieldErrors) {
        this.includeFieldErrors = includeFieldErrors;
    }

    public boolean isIncludeRejectedValues() {
        return includeRejectedValues;
    }

    public void setIncludeRejectedValues(boolean includeRejectedValues) {
        this.includeRejectedValues = includeRejectedValues;
    }
}
