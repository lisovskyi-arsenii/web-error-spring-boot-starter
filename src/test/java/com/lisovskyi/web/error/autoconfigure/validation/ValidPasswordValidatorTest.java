package com.lisovskyi.web.error.autoconfigure.validation;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

class ValidPasswordValidatorTest {

    private ValidPasswordValidator validator;
    private ConstraintValidatorContext context;

    @BeforeEach
    void setUp() {
        validator = new ValidPasswordValidator();
        // buildConstraintViolationWithTemplate(...).addConstraintViolation() is called for
        // every failed rule; a deep-stub mock lets that chain be invoked freely.
        context = mock(ConstraintValidatorContext.class, withSettings().defaultAnswer(org.mockito.Answers.RETURNS_DEEP_STUBS));
        validator.initialize(defaultAnnotation());
    }

    @Test
    void nullValueIsConsideredValid() {
        assertThat(validator.isValid(null, context)).isTrue();
    }

    @Test
    void rejectsPasswordThatIsTooShort() {
        assertThat(validator.isValid("Ab1!", context)).isFalse();
    }

    @Test
    void rejectsPasswordMissingUppercase() {
        assertThat(validator.isValid("lowercase1!", context)).isFalse();
    }

    @Test
    void rejectsPasswordMissingLowercase() {
        assertThat(validator.isValid("UPPERCASE1!", context)).isFalse();
    }

    @Test
    void rejectsPasswordMissingDigit() {
        assertThat(validator.isValid("NoDigitsHere!", context)).isFalse();
    }

    @Test
    void rejectsPasswordMissingSpecialChar() {
        assertThat(validator.isValid("NoSpecial123", context)).isFalse();
    }

    @Test
    void acceptsPasswordSatisfyingAllRules() {
        assertThat(validator.isValid("Str0ng!Pass", context)).isTrue();
    }

    private ValidPassword defaultAnnotation() {
        return new ValidPassword() {
            @Override
            public int minLength() {
                return 8;
            }

            @Override
            public int maxLength() {
                return 72;
            }

            @Override
            public boolean requireUppercase() {
                return true;
            }

            @Override
            public boolean requireLowercase() {
                return true;
            }

            @Override
            public boolean requireDigit() {
                return true;
            }

            @Override
            public boolean requireSpecialChar() {
                return true;
            }

            @Override
            public String message() {
                return "Invalid password";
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
                return ValidPassword.class;
            }
        };
    }
}
