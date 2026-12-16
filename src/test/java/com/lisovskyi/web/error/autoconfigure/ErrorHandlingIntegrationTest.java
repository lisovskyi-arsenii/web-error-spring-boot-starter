package com.lisovskyi.web.error.autoconfigure;

import com.lisovskyi.web.error.autoconfigure.standard.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import com.lisovskyi.web.error.autoconfigure.validation.PasswordsMatch;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
    void aPathThatIsNotAValidUriStillGetsTheErrorBody() throws Exception {
        // Spring fills an empty instance with URI.create(path) itself, so it must never stay empty.
        mockMvc.perform(get("/things/42").with(request -> {
                    request.setRequestURI("/things/a|b");
                    request.setServletPath("/things/42");
                    return request;
                }))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.instance").value("/things/a%7Cb"));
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

    @Test
    void responseStatusExceptionKeepsItsStatus() throws Exception {
        mockMvc.perform(get("/status"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void errorResponseExceptionKeepsItsHeadersAndBody() throws Exception {
        mockMvc.perform(get("/busy"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.title").value("Busy"))
                .andExpect(jsonPath("$.queue").value("imports"))
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void passwordsMatchReadsJavaBeanGetters() throws Exception {
        mockMvc.perform(post("/password-bean").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"a\",\"confirmPassword\":\"a\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void responseStatusAnnotationIsHonoured() throws Exception {
        mockMvc.perform(get("/gone"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("GONE"));
    }

    @Test
    void responseStatusAnnotationOfTheCauseIsHonoured() throws Exception {
        mockMvc.perform(get("/wrapped-gone"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("GONE"));
    }

    @Test
    void methodNotAllowedTellsWhichMethodsAre() throws Exception {
        mockMvc.perform(post("/search"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "GET"))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unsupportedMediaTypeTellsWhichTypesAre() throws Exception {
        mockMvc.perform(post("/register").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(header().exists("Accept"))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void invalidReturnValueIsTheServersFault() throws Exception {
        mockMvc.perform(get("/invalid-result"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void missingMultipartPartIs400() throws Exception {
        mockMvc.perform(multipart("/upload"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void unacceptableMediaTypeIs406() throws Exception {
        mockMvc.perform(get("/json-only").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable());
    }

    @Test
    void tooLargeUploadIs413() throws Exception {
        mockMvc.perform(get("/too-large"))
                .andExpect(status().is(413));
    }

    @Test
    void illegalArgumentDoesNotLeakItsMessage() throws Exception {
        mockMvc.perform(get("/illegal"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.detail").value("Invalid request"));
    }

    @Test
    void fieldErrorsCarryTheConstraintCode() throws Exception {
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\"}"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("NotBlank"));
        mockMvc.perform(get("/search").param("page", "0"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("Min"));
        mockMvc.perform(get("/notify").param("recipient", ""))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("NotBlank"));
    }

    @Test
    void bodyErrorsSurviveWhenTheMethodAlsoHasAParameterConstraint() throws Exception {
        mockMvc.perform(post("/mixed").param("page", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"));
    }

    @Test
    void classLevelViolationIsReported() throws Exception {
        mockMvc.perform(post("/misconfigured").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"a\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("PasswordsMatch"));
    }

    @Test
    void passwordsMatchWorksOnANonPublicRecord() throws Exception {
        mockMvc.perform(post("/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"a\",\"confirmPassword\":\"a\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void passwordsMatchHasUsableDefaultFieldNames() throws Exception {
        mockMvc.perform(post("/password-defaults").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"a\",\"confirmPassword\":\"a\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void missingConfirmationIsReportedOnTheConfirmationField() throws Exception {
        mockMvc.perform(post("/password").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"a\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("confirmPassword"));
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

        @GetMapping("/status")
        void status() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        @GetMapping("/busy")
        void busy() {
            ErrorResponseException busy = new ErrorResponseException(HttpStatus.SERVICE_UNAVAILABLE);
            busy.getHeaders().add("Retry-After", "30");
            busy.setTitle("Busy");
            busy.getBody().setProperty("queue", "imports");
            throw busy;
        }

        @PostMapping("/password-bean")
        void passwordBean(@RequestBody @Valid BeanPasswordRequest request) {
        }

        @GetMapping("/gone")
        void gone() {
            throw new GoneException();
        }

        @GetMapping("/wrapped-gone")
        void wrappedGone() {
            throw new IllegalStateException(new GoneException());
        }

        @NotBlank
        @GetMapping("/invalid-result")
        String invalidResult() {
            return "";
        }

        @PostMapping("/upload")
        void upload(@RequestPart("photo") MultipartFile photo) {
        }

        @GetMapping(value = "/json-only", produces = MediaType.APPLICATION_JSON_VALUE)
        String jsonOnly() {
            return "{}";
        }

        @GetMapping("/too-large")
        void tooLarge() {
            throw new MaxUploadSizeExceededException(1);
        }

        @GetMapping("/illegal")
        void illegal() {
            throw new IllegalArgumentException("sensitive internal detail");
        }

        @PostMapping("/mixed")
        void mixed(@RequestBody @Valid RegisterRequest request, @RequestParam("page") @Min(1) int page) {
        }

        @PostMapping("/misconfigured")
        void misconfigured(@RequestBody @Valid Misconfigured request) {
        }

        @PostMapping("/password")
        void password(@RequestBody @Valid PasswordRequest request) {
        }

        @PostMapping("/password-defaults")
        void passwordDefaults(@RequestBody @Valid DefaultPasswordRequest request) {
        }

        @GetMapping("/boom")
        void boom() {
            throw new RuntimeException("sensitive internal detail");
        }
    }

    @ResponseStatus(HttpStatus.GONE)
    static class GoneException extends RuntimeException {
    }

    @PasswordsMatch
    static class BeanPasswordRequest {
        private String password;
        private String confirmPassword;

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getConfirmPassword() {
            return confirmPassword;
        }

        public void setConfirmPassword(String confirmPassword) {
            this.confirmPassword = confirmPassword;
        }
    }

    record RegisterRequest(@NotBlank String email) {
    }

    @PasswordsMatch(originalPassword = "password", confirmPassword = "confirmPassword")
    record PasswordRequest(String password, String confirmPassword) {
    }

    @PasswordsMatch
    record DefaultPasswordRequest(String password, String confirmPassword) {
    }

    @PasswordsMatch(originalPassword = "nope", confirmPassword = "nope")
    record Misconfigured(String password) {
    }

    @Validated
    @Service
    static class NotificationService {
        void notify(@NotBlank String recipient) {
        }
    }
}
