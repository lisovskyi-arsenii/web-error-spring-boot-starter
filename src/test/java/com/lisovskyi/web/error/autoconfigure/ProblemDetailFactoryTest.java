package com.lisovskyi.web.error.autoconfigure;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class ProblemDetailFactoryTest {

    private ErrorProperties properties;
    private ProblemDetailFactory factory;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        properties = new ErrorProperties();
        factory = new ProblemDetailFactory(properties);
        request = new MockHttpServletRequest("GET", "/api/things/1");
    }

    @Test
    void usesGivenDetailAndSetsCodeTimestampAndInstance() {
        ProblemDetail result = factory.create(HttpStatus.NOT_FOUND, "NOT_FOUND", "Thing not found", request, null);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getDetail()).isEqualTo("Thing not found");
        assertThat(result.getInstance()).isEqualTo(java.net.URI.create("/api/things/1"));
        assertThat(result.getProperties()).containsEntry("code", "NOT_FOUND");
        assertThat(result.getProperties()).containsKey("timestamp");
    }

    @Test
    void fallsBackToStatusTextWhenDetailIsNullOrBlank() {
        ProblemDetail withNull = factory.create(HttpStatus.BAD_REQUEST, "BAD_REQUEST", null, request, null);
        ProblemDetail withBlank = factory.create(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "   ", request, null);

        assertThat(withNull.getDetail()).isEqualTo(HttpStatus.BAD_REQUEST.toString());
        assertThat(withBlank.getDetail()).isEqualTo(HttpStatus.BAD_REQUEST.toString());
    }

    @Test
    void omitsFieldErrorsPropertyWhenListIsNullOrEmpty() {
        ProblemDetail withNull = factory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "invalid", request, null, null);
        ProblemDetail withEmpty = factory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "invalid", request, List.of(), null);

        assertThat(withNull.getProperties()).doesNotContainKey("fieldErrors");
        assertThat(withEmpty.getProperties()).doesNotContainKey("fieldErrors");
    }

    @Test
    void includesFieldErrorsPropertyWhenListIsNonEmpty() {
        List<FieldErrorDto> fieldErrors = List.of(
                FieldErrorDto.builder().field("email").message("must not be blank").build()
        );

        ProblemDetail result = factory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "invalid", request, fieldErrors, null);

        assertThat(result.getProperties()).containsEntry("fieldErrors", fieldErrors);
    }

    @Test
    void omitsStackTraceByDefault() {
        ProblemDetail result = factory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "boom", request, new RuntimeException("boom"));

        assertThat(result.getProperties()).doesNotContainKey("stackTrace");
    }

    @Test
    void includesStackTraceWhenEnabled() {
        properties.setIncludeStackTrace(true);

        ProblemDetail result = factory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "boom", request, new RuntimeException("boom"));

        assertThat(result.getProperties()).containsKey("stackTrace");
        assertThat((String) result.getProperties().get("stackTrace")).contains("RuntimeException", "boom");
    }

    @Test
    void doesNotThrowWhenStackTraceEnabledButExceptionIsNull() {
        properties.setIncludeStackTrace(true);

        assertThatCode(() -> factory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "boom", request, null))
                .doesNotThrowAnyException();

        ProblemDetail result = factory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "boom", request, null);
        assertThat(result.getProperties()).doesNotContainKey("stackTrace");
    }

    @Test
    void anAddressThatIsNotAValidUriDoesNotBreakTheAnswer() {
        ProblemDetailFactory factory = new ProblemDetailFactory(new ErrorProperties());

        ProblemDetail result = factory.create(HttpStatus.NOT_FOUND, "NOT_FOUND", "nope",
                new MockHttpServletRequest("GET", "/a|b c"), null);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getInstance()).isEqualTo(java.net.URI.create("/a%7Cb%20c"));
    }
}
