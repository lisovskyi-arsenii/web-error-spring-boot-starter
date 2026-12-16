package com.lisovskyi.web.error.autoconfigure;

import com.lisovskyi.web.error.autoconfigure.validation.PasswordsMatchValidator;
import com.lisovskyi.web.error.autoconfigure.validation.ValidPasswordValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.core.io.support.SpringFactoriesLoader;

import static org.assertj.core.api.Assertions.assertThat;

class WebErrorRuntimeHintsTest {

    private final RuntimeHints hints = registeredHints();

    private static RuntimeHints registeredHints() {
        RuntimeHints hints = new RuntimeHints();
        new WebErrorRuntimeHints().registerHints(hints, WebErrorRuntimeHintsTest.class.getClassLoader());
        return hints;
    }

    /** The errors travel inside a {@code Map<String, Object>}, where Spring cannot infer their type. */
    @ParameterizedTest
    @ValueSource(strings = {"field", "rejectedValue", "message", "code"})
    void fieldErrorsCanBeSerialized(String component) {
        assertThat(RuntimeHintsPredicates.reflection()
                .onMethodInvocation(FieldErrorDto.class, component)
                .test(hints)).isTrue();
    }

    @Test
    void theValidatorsCanBeCreated() throws Exception {
        assertThat(RuntimeHintsPredicates.reflection()
                .onConstructorInvocation(PasswordsMatchValidator.class.getConstructor())
                .test(hints)).isTrue();
        assertThat(RuntimeHintsPredicates.reflection()
                .onConstructorInvocation(ValidPasswordValidator.class.getConstructor())
                .test(hints)).isTrue();
    }

    @Test
    void isRegisteredForAotProcessing() {
        assertThat(SpringFactoriesLoader.forResourceLocation("META-INF/spring/aot.factories")
                        .load(RuntimeHintsRegistrar.class))
                .anyMatch(WebErrorRuntimeHints.class::isInstance);
    }
}
