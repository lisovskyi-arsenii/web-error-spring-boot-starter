package com.lisovskyi.web.error.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration
@EnableConfigurationProperties(ErrorProperties.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "app.web.error", name = "enabled", havingValue = "true", matchIfMissing = true)
public class WebErrorAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ProblemDetailFactory problemDetailFactory(ErrorProperties properties) {
        return new ProblemDetailFactory(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler(ErrorProperties properties, ProblemDetailFactory problemDetailFactory) {
        return new GlobalExceptionHandler(properties, problemDetailFactory);
    }


    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.security.access.AccessDeniedException")
    static class SecurityConfiguration {

        @Bean
        @ConditionalOnMissingBean(SecurityExceptionHandler.class)
        public SecurityExceptionHandler securityExceptionHandler(ProblemDetailFactory problemDetailFactory) {
            return new SecurityExceptionHandler(problemDetailFactory);
        }
    }
}
