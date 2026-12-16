package com.lisovskyi.web.error.autoconfigure;

import com.lisovskyi.web.error.autoconfigure.standard.InternalServerErrorException;
import com.lisovskyi.web.error.autoconfigure.standard.ResourceNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private ErrorProperties properties;
    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        properties = new ErrorProperties();
        handler = new GlobalExceptionHandler(properties, new ProblemDetailFactory(properties));
        request = new MockHttpServletRequest("GET", "/api/things/1");
    }

    @Test
    void mapsAppExceptionUsingItsOwnStatusAndCode() {
        ProblemDetail result = handler.handleAppException(
                new ResourceNotFoundException("User", "id", "42"), request);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getProperties()).containsEntry("code", "RESOURCE_NOT_FOUND");
        assertThat(result.getDetail()).isEqualTo("User not found with id: '42'");
    }

    @Test
    void validationExceptionCollectsFieldErrorsByDefault() {
        MethodArgumentNotValidException ex = methodArgumentNotValidException("email", "bad@", "must be a valid email");

        ProblemDetail result = handler.handleValidationException(ex, request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "VALIDATION_FAILED");
        @SuppressWarnings("unchecked")
        List<FieldErrorDto> fieldErrors = (List<FieldErrorDto>) result.getProperties().get("fieldErrors");
        assertThat(fieldErrors).hasSize(1);
        assertThat(fieldErrors.get(0).field()).isEqualTo("email");
        assertThat(fieldErrors.get(0).message()).isEqualTo("must be a valid email");
        // rejectedValues are excluded by default
        assertThat(fieldErrors.get(0).rejectedValue()).isNull();
    }

    @Test
    void validationExceptionIncludesRejectedValueWhenEnabled() {
        properties.setIncludeRejectedValues(true);
        MethodArgumentNotValidException ex = methodArgumentNotValidException("email", "bad@", "must be a valid email");

        ProblemDetail result = handler.handleValidationException(ex, request);

        @SuppressWarnings("unchecked")
        List<FieldErrorDto> fieldErrors = (List<FieldErrorDto>) result.getProperties().get("fieldErrors");
        assertThat(fieldErrors.get(0).rejectedValue()).isEqualTo("bad@");
    }

    @Test
    void validationExceptionOmitsFieldErrorsWhenDisabled() {
        properties.setIncludeFieldErrors(false);
        MethodArgumentNotValidException ex = methodArgumentNotValidException("email", "bad@", "must be a valid email");

        ProblemDetail result = handler.handleValidationException(ex, request);

        assertThat(result.getProperties()).doesNotContainKey("fieldErrors");
    }

    @Test
    void constraintViolationExceptionCollectsFieldErrors() {
        ConstraintViolation<?> violation = mockViolation("page", -1, "must be greater than 0");
        ConstraintViolationException ex = new ConstraintViolationException(Set.of(violation));

        ProblemDetail result = handler.handleConstraintViolation(ex, request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "VALIDATION_FAILED");
        @SuppressWarnings("unchecked")
        List<FieldErrorDto> fieldErrors = (List<FieldErrorDto>) result.getProperties().get("fieldErrors");
        assertThat(fieldErrors).hasSize(1);
        assertThat(fieldErrors.get(0).field()).isEqualTo("page");
        assertThat(fieldErrors.get(0).message()).isEqualTo("must be greater than 0");
    }

    @Test
    void mapsHttpMessageNotReadable() {
        ProblemDetail result = handler.handleHttpMessageNotReadable(
                new org.springframework.http.converter.HttpMessageNotReadableException("bad json", (org.springframework.http.HttpInputMessage) null),
                request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "MALFORMED_JSON");
    }

    @Test
    void mapsMethodNotSupported() {
        ProblemDetail result = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("DELETE"), request).getBody();

        assertThat(result.getStatus()).isEqualTo(405);
        assertThat(result.getProperties()).containsEntry("code", "METHOD_NOT_ALLOWED");
        assertThat(result.getDetail()).contains("DELETE");
    }

    @Test
    void mapsMethodArgumentTypeMismatch() throws NoSuchMethodException {
        Method method = DummyController.class.getDeclaredMethod("byId", Integer.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        MethodArgumentTypeMismatchException ex =
                new MethodArgumentTypeMismatchException("abc", Integer.class, "id", parameter, new NumberFormatException());

        ProblemDetail result = handler.handleTypeMismatch(ex, request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "TYPE_MISMATCH");
        assertThat(result.getDetail()).contains("id", "Integer");
    }

    @Test
    void mapsMissingServletRequestParameter() {
        ProblemDetail result = handler.handleMissingServletRequestParameterException(
                new MissingServletRequestParameterException("page", "int"), request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "MISSING_REQUEST_PARAMETER");
    }

    @Test
    void mapsUnsupportedMediaType() {
        ProblemDetail result = handler.handleHttpMediaTypeNotSupportedException(
                new HttpMediaTypeNotSupportedException("text/plain"), request).getBody();

        assertThat(result.getStatus()).isEqualTo(415);
        assertThat(result.getProperties()).containsEntry("code", "UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void mapsMissingRequestHeader() throws NoSuchMethodException {
        Method method = DummyController.class.getDeclaredMethod("byId", Integer.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        ProblemDetail result = handler.handleMissingHeader(
                new MissingRequestHeaderException("X-Request-Id", parameter), request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "MISSING_REQUEST_HEADER");
    }

    @Test
    void mapsNoResourceFound() {
        ProblemDetail result = handler.handleNoResourceFoundException(
                new NoResourceFoundException(org.springframework.http.HttpMethod.GET, "/nope", "/nope"), request);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getProperties()).containsEntry("code", "NOT_FOUND");
    }

    @Test
    void mapsIllegalArgument() {
        ProblemDetail result = handler.handleIllegalArgument(new IllegalArgumentException("nope"), request);

        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("code", "BAD_REQUEST");
    }

    @Test
    void fallsBackTo500ForUnhandledExceptions() {
        ProblemDetail result = handler.handleUnhandledException(new RuntimeException("kaboom"), request);

        assertThat(result.getStatus()).isEqualTo(500);
        assertThat(result.getProperties()).containsEntry("code", "INTERNAL_SERVER_ERROR");
        // the raw exception message must never leak to the client
        assertThat(result.getDetail()).doesNotContain("kaboom");
    }

    private MethodArgumentNotValidException methodArgumentNotValidException(String field, Object rejectedValue, String message) {
        try {
            Method method = DummyController.class.getDeclaredMethod("byId", Integer.class);
            MethodParameter parameter = new MethodParameter(method, 0);
            BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "target");
            bindingResult.addError(new FieldError("target", field, rejectedValue, false, null, null, message));
            return new MethodArgumentNotValidException(parameter, bindingResult);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private ConstraintViolation<?> mockViolation(String propertyPath, Object invalidValue, String message) {
        @SuppressWarnings("unchecked")
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn(propertyPath);
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getInvalidValue()).thenReturn(invalidValue);
        when(violation.getMessage()).thenReturn(message);
        return violation;
    }

    static class DummyController {
        void byId(Integer id) {
        }
    }

    @Test
    void aServerFailureDeclaredByTheApplicationIsLoggedWithItsCause(CapturedOutput output) {
        handler.handleAppException(
                new InternalServerErrorException("Export failed", new IllegalStateException("disk is full")), request);

        assertThat(output).contains("ERROR").contains("disk is full");
    }

    @Test
    void aClientMistakeIsNotLoggedAsAnError(CapturedOutput output) {
        handler.handleAppException(new ResourceNotFoundException("User", "id", "42"), request);

        assertThat(output).contains("WARN").doesNotContain("ERROR");
    }
}
