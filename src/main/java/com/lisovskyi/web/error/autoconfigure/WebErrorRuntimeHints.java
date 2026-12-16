package com.lisovskyi.web.error.autoconfigure;

import com.lisovskyi.web.error.autoconfigure.validation.PasswordsMatchValidator;
import com.lisovskyi.web.error.autoconfigure.validation.ValidPasswordValidator;
import org.springframework.aot.hint.BindingReflectionHintsRegistrar;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * What a GraalVM native image cannot find out by itself: the field errors are serialized from inside
 * a {@code Map<String, Object>} of the problem detail, and the validators are created by reflection
 * for request types that are not beans.
 */
public class WebErrorRuntimeHints implements RuntimeHintsRegistrar {

    private final BindingReflectionHintsRegistrar bindings = new BindingReflectionHintsRegistrar();

    @Override
    public void registerHints(final RuntimeHints hints, final ClassLoader classLoader) {
        bindings.registerReflectionHints(hints.reflection(), FieldErrorDto.class);
        hints.reflection().registerType(PasswordsMatchValidator.class, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
        hints.reflection().registerType(ValidPasswordValidator.class, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
    }
}
