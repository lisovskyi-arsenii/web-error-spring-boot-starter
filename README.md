# lisovskyi-web-error-starter

![Java](https://img.shields.io/badge/Java-25-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-brightgreen?logo=springboot)
![Version](https://img.shields.io/badge/version-1.1.1-blue)
![License](https://img.shields.io/badge/license-Apache%202.0-green)

A Spring Boot auto-configuration library that provides a consistent, [RFC 7807](https://www.rfc-editor.org/rfc/rfc7807) `ProblemDetail`-based error response format for REST APIs. It handles all common exception types — application-level, Bean Validation, Spring Security, and unhandled — and maps them to a uniform JSON body without any configuration required in the consumer service.

---

## Project Overview

Every Spring Boot REST API must handle errors: validation failures, missing resources, access denied, malformed requests, and unexpected exceptions. Without a shared contract, each service invents its own error format, making client-side error handling inconsistent and fragile.

`lisovskyi-web-error-starter` solves this by auto-registering a `@RestControllerAdvice` that catches all standard exception types and serialises them into Spring's built-in `ProblemDetail` (`application/problem+json`), extended with a few custom fields (`code`, `timestamp`, `fieldErrors`, `stackTrace`). It also ships a base `AppException` class, a set of ready-to-use standard exceptions, and two Bean Validation constraints (`@PasswordsMatch`, `@ValidPassword`) — so consumer services need zero error-handling boilerplate.

---

## Features

- ✅ **Unified `ProblemDetail` responses** — every error is serialised as RFC 7807 `application/problem+json`: `type`, `title`, `status`, `detail`, `instance`, plus `code`, `timestamp`, `fieldErrors` (optional), `stackTrace` (optional).
- ✅ **`GlobalExceptionHandler`** — handles:
  - `AppException` and all its subclasses (custom application exceptions)
  - `MethodArgumentNotValidException` — `@Valid` request body failures, with per-field details
  - `HandlerMethodValidationException` — `@Validated` method-parameter failures (`@RequestParam`, `@PathVariable`, …), with per-field details
  - `ConstraintViolationException` — service-layer `@Validated` method validation failures, with per-field details
  - `HttpMessageNotReadableException` — malformed JSON request body
  - `HttpRequestMethodNotSupportedException` — wrong HTTP verb
  - `MethodArgumentTypeMismatchException` — path/query parameter type errors
  - `MissingServletRequestParameterException` — a required query parameter is absent
  - `HttpMediaTypeNotSupportedException` — unsupported `Content-Type`
  - `MissingRequestHeaderException` — a required header is absent
  - `NoResourceFoundException` — no handler/static resource matches the request
  - `IllegalArgumentException` — generic argument errors thrown by application code
  - `Exception` — catch-all fallback for unexpected errors (never leaks the raw message)
- ✅ **`SecurityExceptionHandler`** — conditionally registered when Spring Security is on the classpath. Handles `AccessDeniedException` (also covers `AuthorizationDeniedException`, its Spring Security 6+ subtype) → 403, and `AuthenticationException` → 401. Explicitly ordered ahead of `GlobalExceptionHandler` so its catch-all can't shadow these.
- ✅ **`AppException` base class** — extend it to define domain-specific exceptions with an HTTP status and a machine-readable error code.
- ✅ **Standard exceptions** — ready-to-throw out of the box:
  - `ResourceNotFoundException` — 404 / `RESOURCE_NOT_FOUND`
  - `ResourceAlreadyExistsException` — 409 / `RESOURCE_ALREADY_EXISTS`
  - `BadRequestException` — 400 / `BAD_REQUEST`
  - `ForbiddenOperationException` — 403 / `FORBIDDEN_OPERATION`
  - `UnauthorizedException` — 401 / `UNAUTHORIZED`
  - `InternalServerErrorException` — 500 / `INTERNAL_SERVER_ERROR`
- ✅ **`@PasswordsMatch`** — class-level Bean Validation constraint comparing two accessor-named fields (e.g. `password` / `confirmPassword`) on a DTO or record.
- ✅ **`@ValidPassword`** — field/parameter-level Bean Validation constraint enforcing password policy (length, uppercase, lowercase, digit, special character); emits one violation per unmet rule instead of a single generic message.
- ✅ **Security-sensitive defaults** — stack traces and rejected values are **disabled by default**; field-level errors are included by default.
- ✅ **Conditional** — the entire handler can be disabled via `app.web.error.enabled=false`.

---

## Technologies Used

| Technology | Version |
|---|---|
| Java | 25 (minimum: 21) |
| Spring Boot BOM | 4.1.1 |
| Spring Boot Starter Web | (BOM-managed) |
| Spring Boot Starter Validation | (BOM-managed) |
| Spring Security | (BOM-managed, optional) |
| Gradle | (wrapper included) |

> **Java version note:** The library is compiled with JDK 25. Consumer services must use JDK **21 or later** (the minimum LTS version compatible with Spring Boot 4.x).

> This library does **not** use Lombok — DTOs use plain Java records with a hand-written builder (see `FieldErrorDto`).

---

## Project Structure

```
lisovskyi-web-error-starter/
└── src/main/java/com/lisovskyi/web/error/autoconfigure/
    ├── WebErrorAutoConfiguration.java      # Auto-configuration entry point
    ├── ErrorProperties.java                # Configuration properties (prefix: app.web.error)
    ├── ProblemDetailFactory.java            # Builds the ProblemDetail body shared by all handlers
    ├── FieldErrorDto.java                  # Per-field validation error detail
    ├── GlobalExceptionHandler.java         # @RestControllerAdvice for all general exceptions
    ├── SecurityExceptionHandler.java       # @RestControllerAdvice for Spring Security exceptions (conditional)
    ├── base/
    │   └── AppException.java              # Abstract base class for custom application exceptions
    ├── standard/
    │   ├── ResourceNotFoundException.java         # 404 RESOURCE_NOT_FOUND
    │   ├── ResourceAlreadyExistsException.java    # 409 RESOURCE_ALREADY_EXISTS
    │   ├── BadRequestException.java               # 400 BAD_REQUEST
    │   ├── ForbiddenOperationException.java       # 403 FORBIDDEN_OPERATION
    │   ├── UnauthorizedException.java             # 401 UNAUTHORIZED
    │   └── InternalServerErrorException.java      # 500 INTERNAL_SERVER_ERROR
    └── validation/
        ├── PasswordsMatch.java            # @PasswordsMatch class-level constraint annotation
        ├── PasswordsMatchValidator.java   # Constraint validator implementation
        ├── ValidPassword.java             # @ValidPassword field/parameter constraint annotation
        └── ValidPasswordValidator.java    # Constraint validator implementation
```

---

## Prerequisites

- Java **21+** (compiled against JDK 25)
- Gradle (wrapper `gradlew` / `gradlew.bat` is bundled)
- A Spring Boot **4.1.x** consumer project with `spring-boot-starter-web`

---

## Installation

Published to Maven Central via the [`com.vanniktech.maven.publish`](https://github.com/vanniktech/gradle-maven-publish-plugin) plugin — no extra repository declaration is needed beyond `mavenCentral()`.

### Gradle (Kotlin DSL)

```kotlin
// build.gradle.kts
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.lisovskyi-arsenii:lisovskyi-web-error-starter:1.1.1")
}
```

### Maven

```xml
<!-- pom.xml -->
<dependencies>
  <dependency>
    <groupId>io.github.lisovskyi-arsenii</groupId>
    <artifactId>lisovskyi-web-error-starter</artifactId>
    <version>1.1.1</version>
  </dependency>
</dependencies>
```

To build and test a change locally without waiting on a Central release, publish to your local Maven repository instead:

```bash
./gradlew publishToMavenLocal
```

then add `mavenLocal()` to `repositories { }` in the consumer project.

No additional configuration is required. Auto-configuration activates automatically.

---

## Configuration

All properties are under the `app.web.error` prefix. All are **optional** — defaults are production-safe.

### With Spring Security (default)

When `spring-boot-starter-security` is on the classpath, the `SecurityExceptionHandler` bean is registered automatically and maps `AccessDeniedException` → 403 and `AuthenticationException` → 401.

```yaml
# application.yml — Spring Security present (default)
app:
  web:
    error:
      enabled: true                  # default: true
      include-stack-trace: false     # default: false — NEVER enable in production
      include-field-errors: true     # default: true
      include-rejected-values: false # default: false — disable if fields may hold sensitive data
```

### Without Spring Security

If your service does not include `spring-boot-starter-security`, the `SecurityExceptionHandler` bean is not registered (guarded by `@ConditionalOnClass`). Everything else works normally — `GlobalExceptionHandler` still handles all non-security exceptions.

```yaml
# application.yml — no Spring Security on classpath
app:
  web:
    error:
      enabled: true
      include-stack-trace: false
      include-field-errors: true
      include-rejected-values: false
```

No extra steps are needed. The starter detects the absence of Spring Security automatically.

> **Security note:** `include-stack-trace` and `include-rejected-values` are `false` by default. Enable `include-stack-trace` **only** in local development environments — stack traces may expose internal implementation details and package structure to clients.

---

## API Documentation

There is no REST API exposed by this starter itself. It intercepts exceptions thrown by consumer services and transforms them into a standard [`ProblemDetail`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html) body, served as `application/problem+json`.

### Response schema

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "User not found with id: '123e4567-e89b-12d3-a456-426614174000'",
  "instance": "/api/users/123e4567-e89b-12d3-a456-426614174000",
  "code": "RESOURCE_NOT_FOUND",
  "timestamp": "2026-09-13T10:00:00.123456Z",
  "fieldErrors": [
    {
      "field": "email",
      "rejectedValue": null,
      "message": "must be a valid email address",
      "code": "Email"
    }
  ]
}
```

- `type`, `title`, `status`, `detail`, `instance` are Spring's standard RFC 7807 fields.
- `code` and `timestamp` are always present.
- `fieldErrors` is present **only** when there are field-level violations to report (and only when `include-field-errors` is enabled).
- `stackTrace` is present **only** when `include-stack-trace: true` — omitted otherwise.
- `rejectedValue` inside each field error is `null` unless `include-rejected-values: true`.
- `code` inside each field error is the constraint name (`NotBlank`, `Min`, `PasswordsMatch`), so a client can translate it.
- Class-level constraints are listed too; when they name no property, `field` is the object name.

### Error codes by exception type

| Exception | HTTP Status | Code |
|---|---|---|
| `ResourceNotFoundException` | 404 | `RESOURCE_NOT_FOUND` |
| `ResourceAlreadyExistsException` | 409 | `RESOURCE_ALREADY_EXISTS` |
| `BadRequestException` | 400 | `BAD_REQUEST` |
| `ForbiddenOperationException` | 403 | `FORBIDDEN_OPERATION` |
| `UnauthorizedException` | 401 | `UNAUTHORIZED` |
| `InternalServerErrorException` | 500 | `INTERNAL_SERVER_ERROR` |
| Any other `AppException` subclass | *(defined by the exception)* | *(defined by the exception)* |
| `MethodArgumentNotValidException` | 400 | `VALIDATION_FAILED` |
| `HandlerMethodValidationException` | 400 | `VALIDATION_FAILED` |
| `ConstraintViolationException` | 400 | `VALIDATION_FAILED` |
| `HttpMessageNotReadableException` | 400 | `MALFORMED_JSON` |
| `HttpRequestMethodNotSupportedException` | 405 | `METHOD_NOT_ALLOWED` |
| `MethodArgumentTypeMismatchException` | 400 | `TYPE_MISMATCH` |
| `MissingServletRequestParameterException` | 400 | `MISSING_REQUEST_PARAMETER` |
| `HttpMediaTypeNotSupportedException` | 415 | `UNSUPPORTED_MEDIA_TYPE` |
| `MissingRequestHeaderException` | 400 | `MISSING_REQUEST_HEADER` |
| `NoResourceFoundException` | 404 | `NOT_FOUND` |
| `IllegalArgumentException` | 400 | `BAD_REQUEST` (the exception message is logged, not returned) |
| `AccessDeniedException` / `AuthorizationDeniedException` | 403 | `FORBIDDEN` |
| `AuthenticationException` | 401 | `UNAUTHORIZED` |
| Spring `ErrorResponse` exceptions, including `ResponseStatusException` | *(their own)* | status name, e.g. `NOT_FOUND` |
| Exceptions annotated with `@ResponseStatus` | *(from the annotation)* | status name |
| Any other `Exception` | 500 | `INTERNAL_SERVER_ERROR` |

### Changes in 1.1.1

- **GraalVM native image:** the starter registers the runtime hints for `fieldErrors` and its validators.
- `405` and `415` keep their `Allow` and `Accept` headers.
- An `AppException` with a `5xx` status is logged as an error with its stack trace.
- `@ResponseStatus` on the cause of an exception is honoured.
- A controller's invalid return value is `500`, not `400`, and its details are not sent to the client.
- A request path that is not a valid URI no longer breaks the error response.

### Changes in 1.1.0

- Spring's own web exceptions, `ResponseStatusException` and `@ResponseStatus` keep their status instead of becoming `500`.
- `IllegalArgumentException` no longer returns its message to the client.
- Field errors gained `code`; class-level errors and `@Valid` body errors are no longer dropped.
- `@PasswordsMatch` works on non-public types and JavaBean getters, defaults to `password` / `confirmPassword`, and reports a missing value on the confirmation field.
- `ResponseStatusException` and `ErrorResponseException` keep their headers, title and properties.

---

## Usage Examples

### 1. Throw a standard exception

```java
@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User findById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
    }

    public User create(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ResourceAlreadyExistsException("User", "email", request.email());
        }
        // ...
        return null;
    }
}
```

### 2. Define a custom domain exception

```java
public class BookingConflictException extends AppException {
    public BookingConflictException(String message) {
        super(message, HttpStatus.CONFLICT, "BOOKING_CONFLICT");
    }
}

// Throw it anywhere — the handler catches AppException and its subclasses:
throw new BookingConflictException("The requested time slot is already taken");
```

Response:
```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "The requested time slot is already taken",
  "instance": "/api/bookings",
  "code": "BOOKING_CONFLICT",
  "timestamp": "2026-09-13T10:00:00.123456Z"
}
```

### 3. Use `@PasswordsMatch` on a registration DTO

```java
@PasswordsMatch(
    originalPassword = "password",
    confirmPassword  = "confirmPassword",
    message          = "Passwords do not match"
)
public record RegisterRequest(
    @NotBlank String email,
    @NotBlank String password,
    @NotBlank String confirmPassword
) {}
```

```java
@PostMapping("/register")
public ResponseEntity<Void> register(@RequestBody @Valid RegisterRequest request) {
    authService.register(request);
    return ResponseEntity.status(HttpStatus.CREATED).build();
}
```

If the passwords do not match, the response is automatically:
```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed for one or more fields",
  "instance": "/api/auth/register",
  "code": "VALIDATION_FAILED",
  "timestamp": "2026-09-13T10:00:00.123456Z",
  "fieldErrors": [
    {
      "field": "confirmPassword",
      "rejectedValue": null,
      "message": "Passwords do not match"
    }
  ]
}
```

### 4. Use `@ValidPassword` to enforce a password policy

```java
public record ChangePasswordRequest(
    @ValidPassword(minLength = 10, requireSpecialChar = true)
    String newPassword
) {}
```

A password that fails several rules at once yields one field error per unmet rule:
```json
{
  "code": "VALIDATION_FAILED",
  "fieldErrors": [
    { "field": "newPassword", "rejectedValue": null, "message": "Password must be between 10 and 72 characters" },
    { "field": "newPassword", "rejectedValue": null, "message": "Password must contain an uppercase letter" },
    { "field": "newPassword", "rejectedValue": null, "message": "Password must contain a special character" }
  ]
}
```

---

## Known Limitations

- **`GlobalExceptionHandler` vs Spring's `DefaultHandlerExceptionResolver`** — Spring MVC has its own built-in handler for some exceptions. The starter's `@RestControllerAdvice` takes precedence for all the exceptions listed in the error code table above, but any other exception goes to the catch-all `Exception` handler: Spring `ErrorResponse` exceptions and `@ResponseStatus` (also on a cause) keep their status, everything else returns a 500.
- **`@PasswordsMatch` uses reflection** — the validator resolves field values via `getClass().getMethod(fieldName)`. If the annotated type does not expose a no-arg getter (or record accessor) for the specified field names, the constraint fails validation and logs an error — at validation time, not at startup. Verify field names match accessor names.
- **`SecurityExceptionHandler` requires Spring Security on the classpath** — it is registered via `@ConditionalOnClass(AccessDeniedException.class)`. If you add `spring-boot-starter-security` later and the handler does not appear, ensure `WebErrorAutoConfiguration` is not excluded via `spring.autoconfigure.exclude`.
- **`spring-boot-autoconfigure` is a `compileOnly` dependency** — this starter relies on the consumer application already bringing `spring-boot-autoconfigure` transitively (true for any normal Spring Boot application via `spring-boot-starter`). A non-Spring-Boot consumer would need to add it explicitly.
- **Stack traces in responses** — `include-stack-trace=true` is safe in development but must never be enabled in production. Stack traces expose internal package structure, dependency versions, and logic paths that attackers can use for reconnaissance.

---

## Testing

```bash
./gradlew test
```

The test suite lives under `src/test/java` and covers:

- `ProblemDetailFactoryTest` — detail fallback, `code`/`timestamp` properties, conditional `fieldErrors`/`stackTrace` inclusion, and the null-exception guard.
- `GlobalExceptionHandlerTest` — every `@ExceptionHandler` method, including the `includeFieldErrors`/`includeRejectedValues` toggles.
- `SecurityExceptionHandlerTest` — `AccessDeniedException` → 403, `AuthenticationException` → 401.
- `WebErrorAutoConfigurationTest` — conditional bean wiring: default registration, `app.web.error.enabled=false`, Spring Security present/absent (via a filtered classloader), non-servlet applications, and user-defined bean overrides (`@ConditionalOnMissingBean`).
- `validation/ValidPasswordValidatorTest` and `validation/PasswordsMatchValidatorTest` — constraint logic in isolation.
- `ErrorHandlingIntegrationTest` — end-to-end `MockMvc` tests through the real auto-configuration, including a regression test for the `@RestControllerAdvice` ordering between `SecurityExceptionHandler` and `GlobalExceptionHandler`, and for `fieldErrors` actually reaching the response body.

---

## Versioning

Neither the published artifact version nor its Maven `groupId` are set in `build.gradle.kts` — both come from [`gradle.properties`](gradle.properties) at the project root:

```properties
group=io.github.lisovskyi-arsenii
version=1.1.1
```

Gradle reads `group`/`version` automatically as the project coordinates, and `build.gradle.kts` just forwards them (`project.group`, `project.version`) into the `mavenPublishing { coordinates(...) }` block read by the `com.vanniktech.maven.publish` plugin — so they end up on the built JAR, the generated POM, and the Maven Central release without any extra wiring in the build script. To release a new version, bump the `version` line here.

---

## Contributing

Contributions are welcome!

1. Fork the repository and create your feature branch from `main`.
2. Make sure the project builds and tests pass: `./gradlew build`.
3. Keep code style consistent with the existing conventions (plain Java, records, `@RestControllerAdvice`).
4. When adding new exception handlers, add a corresponding entry to the error codes table in this README.
5. Open a pull request describing what you changed and why.

---

## License

This project is licensed under the **Apache License 2.0** — see the [LICENSE](LICENSE) file for details.

Key points of Apache 2.0:
- ✅ Free to use, modify, and distribute
- ✅ Can be used in commercial and proprietary projects
- ✅ Patent grant — contributors grant users a license to any patents covering the contribution
- ✅ Must preserve copyright and license notices
- ✅ Changes to the source must be stated
