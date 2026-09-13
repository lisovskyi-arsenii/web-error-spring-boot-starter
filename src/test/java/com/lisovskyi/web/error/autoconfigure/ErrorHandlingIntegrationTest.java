package com.lisovskyi.web.error.autoconfigure;

import com.lisovskyi.web.error.autoconfigure.standard.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Service;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests running the real auto-configuration through {@link MockMvc}, so they exercise
 * the same {@code @RestControllerAdvice} ordering and conditional wiring a consumer application
 * would get — not just the handler methods in isolation.
 */
@SpringBootTest(classes = ErrorHandlingIntegrationTest.TestApplication.class)
@AutoConfigureMockMvc
class ErrorHandlingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void appExceptionIsMappedToItsDeclaredStatusAndCode() throws Exception {
        mockMvc.perform(get("/things/42"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Thing not found with id: '42'"));
    }

    @Test
    void accessDeniedIsMappedTo403NotTheCatchAll500() throws Exception {
        // Regresses the exact bug the SecurityExceptionHandler/GlobalExceptionHandler @Order
        // javadoc warns about: without the correct ordering this comes back as a 500.
        mockMvc.perform(get("/secure/denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void authenticationFailureIsMappedTo401NotTheCatchAll500() throws Exception {
        mockMvc.perform(get("/secure/unauthenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void requestBodyValidationFailureIncludesFieldErrors() throws Exception {
        // Regresses the bug where ProblemDetailFactory accepted a fieldErrors list but never
        // attached it to the response.
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"))
                .andExpect(jsonPath("$.fieldErrors[0].message").exists());
    }

    @Test
    void handlerMethodValidationFailureIncludesFieldErrors() throws Exception {
        mockMvc.perform(get("/search").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("page"));
    }

    @Test
    void serviceLevelConstraintViolationIsMappedTo400() throws Exception {
        mockMvc.perform(get("/notify").param("recipient", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void unhandledExceptionFallsBackTo500WithoutLeakingTheMessage() throws Exception {
        mockMvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.detail").value("An unexpected internal server error occurred"));
    }

    @Configuration
    @EnableAutoConfiguration
    @ComponentScan
    static class TestApplication {

        // Spring Security auto-configures a "deny everything unless authenticated" filter
        // chain by default. These tests are about exception handling, not authentication, so
        // permit everything and let the controller methods throw their exceptions directly.
        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                    .csrf(AbstractHttpConfigurer::disable)
                    .build();
        }
    }

    @RestController
    static class TestController {

        private final NotificationService notificationService;

        TestController(NotificationService notificationService) {
            this.notificationService = notificationService;
        }

        @GetMapping("/things/{id}")
        void getThing(@PathVariable("id") String id) {
            throw new ResourceNotFoundException("Thing", "id", id);
        }

        @GetMapping("/secure/denied")
        void denied() {
            throw new AccessDeniedException("no access");
        }

        @GetMapping("/secure/unauthenticated")
        void unauthenticated() {
            throw new BadCredentialsException("bad credentials");
        }

        @PostMapping("/register")
        void register(@RequestBody @Valid RegisterRequest request) {
        }

        @GetMapping("/search")
        void search(@RequestParam("page") @Min(1) int page) {
        }

        @GetMapping("/notify")
        void notify(@RequestParam("recipient") String recipient) {
            notificationService.notify(recipient);
        }

        @GetMapping("/boom")
        void boom() {
            throw new RuntimeException("sensitive internal detail");
        }
    }

    record RegisterRequest(@NotBlank String email) {
    }

    @Validated
    @Service
    static class NotificationService {
        void notify(@NotBlank String recipient) {
        }
    }
}
