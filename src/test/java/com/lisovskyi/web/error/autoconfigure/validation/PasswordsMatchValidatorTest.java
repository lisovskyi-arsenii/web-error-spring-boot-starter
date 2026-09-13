package com.lisovskyi.web.error.autoconfigure.validation;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

class PasswordsMatchValidatorTest {

    private PasswordsMatchValidator validator;
    private ConstraintValidatorContext context;

    private record RegisterRequest(String password, String confirmPassword) {
    }

    @BeforeEach
    void setUp() {
        validator = new PasswordsMatchValidator();
        context = mock(ConstraintValidatorContext.class, withSettings().defaultAnswer(RETURNS_DEEP_STUBS));
        validator.initialize(annotation("password", "confirmPassword"));
    }

    @Test
    void validWhenPasswordsMatch() {
        assertThat(validator.isValid(new RegisterRequest("secret1", "secret1"), context)).isTrue();
    }

    @Test
    void invalidWhenPasswordsDiffer() {
        assertThat(validator.isValid(new RegisterRequest("secret1", "secret2"), context)).isFalse();
    }

    @Test
    void validWhenBothPasswordsAreNull() {
        assertThat(validator.isValid(new RegisterRequest(null, null), context)).isTrue();
    }

    @Test
    void invalidWhenOnlyOnePasswordIsNull() {
        assertThat(validator.isValid(new RegisterRequest("secret1", null), context)).isFalse();
    }

    @Test
    void nullTargetIsInvalid() {
        assertThat(validator.isValid(null, context)).isFalse();
    }

    @Test
    void invalidWhenConfiguredAccessorDoesNotExist() {
        validator.initialize(annotation("password", "doesNotExist"));

        assertThat(validator.isValid(new RegisterRequest("secret1", "secret1"), context)).isFalse();
    }

    private PasswordsMatch annotation(String originalPassword, String confirmPassword) {
        return new PasswordsMatch() {
            @Override
            public String originalPassword() {
                return originalPassword;
            }

            @Override
            public String confirmPassword() {
                return confirmPassword;
            }

            @Override
            public String message() {
                return "Passwords do not match";
            }

            @Override
            public Class<?>[] groups() {
                return new Class<?>[0];
            }

            @Override
            public Class<? extends jakarta.validation.Payload>[] payload() {
                return new Class[0];
            }

            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return PasswordsMatch.class;
            }
        };
    }
}
