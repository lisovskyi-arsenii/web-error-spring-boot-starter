package com.lisovskyi.web.error.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityExceptionHandlerTest {

    private final ErrorProperties properties = new ErrorProperties();
    private final SecurityExceptionHandler handler = new SecurityExceptionHandler(new ProblemDetailFactory(properties));
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/secure");

    @Test
    void mapsAccessDeniedTo403() {
        ProblemDetail result = handler.handleAccessDenied(new AccessDeniedException("no"), request);

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getProperties()).containsEntry("code", "FORBIDDEN");
    }

    @Test
    void mapsAuthenticationFailureTo401() {
        ProblemDetail result = handler.handleAuthentication(new BadCredentialsException("bad creds"), request);

        assertThat(result.getStatus()).isEqualTo(401);
        assertThat(result.getProperties()).containsEntry("code", "UNAUTHORIZED");
        // must not leak the underlying authentication failure reason
        assertThat(result.getDetail()).doesNotContain("bad creds");
    }
}
