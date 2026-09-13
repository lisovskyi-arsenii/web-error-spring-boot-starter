package com.lisovskyi.web.error.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class WebErrorAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(WebErrorAutoConfiguration.class));

    @Test
    void registersCoreBeansByDefault() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(ErrorProperties.class);
            assertThat(context).hasSingleBean(ProblemDetailFactory.class);
            assertThat(context).hasSingleBean(GlobalExceptionHandler.class);
        });
    }

    @Test
    void registersSecurityHandlerWhenSpringSecurityIsOnTheClasspath() {
        contextRunner.run(context ->
                assertThat(context).hasSingleBean(SecurityExceptionHandler.class));
    }

    @Test
    void doesNotRegisterSecurityHandlerWhenSpringSecurityIsAbsent() {
        contextRunner
                .withClassLoader(new FilteredClassLoader(AccessDeniedException.class))
                .run(context -> assertThat(context).doesNotHaveBean(SecurityExceptionHandler.class));
    }

    @Test
    void backsOffCompletelyWhenDisabledByProperty() {
        contextRunner
                .withPropertyValues("app.web.error.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(GlobalExceptionHandler.class);
                    assertThat(context).doesNotHaveBean(SecurityExceptionHandler.class);
                });
    }

    @Test
    void isNotActivatedForNonServletApplications() {
        new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(WebErrorAutoConfiguration.class))
                .run(context -> assertThat(context).doesNotHaveBean(GlobalExceptionHandler.class));
    }

    @Test
    void respectsUserDefinedBeansViaConditionalOnMissingBean() {
        contextRunner.withUserConfiguration(CustomHandlerConfig.class).run(context -> {
            assertThat(context).hasSingleBean(GlobalExceptionHandler.class);
            assertThat(context.getBean(GlobalExceptionHandler.class)).isSameAs(CustomHandlerConfig.CUSTOM_HANDLER);
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomHandlerConfig {

        static final GlobalExceptionHandler CUSTOM_HANDLER =
                new GlobalExceptionHandler(new ErrorProperties(), new ProblemDetailFactory(new ErrorProperties()));

        @Bean
        GlobalExceptionHandler globalExceptionHandler() {
            return CUSTOM_HANDLER;
        }
    }
}
