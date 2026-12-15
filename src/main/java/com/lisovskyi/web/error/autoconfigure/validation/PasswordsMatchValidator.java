package com.lisovskyi.web.error.autoconfigure.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Objects;

/**
 * Validator for the {@link PasswordsMatch} constraint.
 * Uses reflection to read two named accessor methods on the validated object
 * and compares their values for equality.
 */
public class PasswordsMatchValidator implements ConstraintValidator<PasswordsMatch, Object> {

    private static final Logger log = LoggerFactory.getLogger(PasswordsMatchValidator.class);

    private String originalField;
    private String confirmField;

    @Override
    public void initialize(PasswordsMatch constraintAnnotation) {
        this.originalField = constraintAnnotation.originalPassword();
        this.confirmField  = constraintAnnotation.confirmPassword();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        if (value == null) {
            return false;
        }

        try {
            Object originalValue = read(value, originalField);
            Object confirmValue  = read(value, confirmField);
            boolean matches = Objects.equals(originalValue, confirmValue);

            // Point the violation at the confirm-password field so the error appears
            // on the right field in the response (instead of at class level).
            if (!matches) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                        .addPropertyNode(confirmField)
                        .addConstraintViolation();
            }

            return matches;
        } catch (ReflectiveOperationException | RuntimeException e) {
            // A wrong field name would otherwise reject every request without a trace.
            log.error("@PasswordsMatch on {} cannot read '{}' or '{}'",
                    value.getClass().getName(), originalField, confirmField, e);
            return false;
        }
    }

    /** Reads a record-style accessor, or else the JavaBean getter. */
    private static Object read(Object target, String name) throws ReflectiveOperationException {
        Method accessor;
        try {
            accessor = target.getClass().getMethod(name);
        } catch (NoSuchMethodException notAnAccessor) {
            accessor = target.getClass().getMethod("get" + Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
        // A public accessor on a non-public record or class is not invocable from here otherwise.
        accessor.trySetAccessible();
        return accessor.invoke(target);
    }
}
