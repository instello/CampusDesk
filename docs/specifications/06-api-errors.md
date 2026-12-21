[Feature specifications](README.md) · [GitHub issue #6](https://github.com/instello/CampusDesk/issues/6) · Closed as completed

# Standardize API errors with RFC 9457 Problem Details

## Study guide · Sessions 4, 5 and 7

Compare the two response examples below with the [frontend request tests](../../frontend/tests/request.test.ts).

**Predict the outcome** — How should the UI handle a malformed JSON body compared with a well-formed body containing an invalid email?

<details>
<summary>Check your reasoning</summary>

A malformed body gets a general error. A validation response includes field violations. Use the target to place the message beside the email input.

</details>

### Trace the requirement in CampusDesk

- [Frontend · response.ts](../../frontend/src/api/response.ts)
- [Backend · ApiExceptionHandler.java](../../backend/src/main/java/in/campus/desk/backend/common/exceptions/ApiExceptionHandler.java)
- [Test · returnsFieldViolationsForInvalidBody](../../backend/src/test/java/in/campus/desk/backend/common/exceptions/ApiExceptionHandlerTest.java)

From `backend/` with Docker running, try this focused test.

```sh
./mvnw -Dtest=ApiExceptionHandlerTest#returnsFieldViolationsForInvalidBody test
```

## Problem and outcome

CampusDesk clients need a consistent way to display errors and map validation messages to form fields. Adopt [RFC 9457 Problem Details](https://www.rfc-editor.org/rfc/rfc9457.html) across CampusDesk HTTP APIs.

## Scope

- **In scope** — Shared error serialization, general and field validation errors, framework and security error handling, and OpenAPI response schemas.
- **Out of scope** — Changes to success responses or endpoint-specific status codes.

## Functional requirements

### Handle a general API error

- **User story** — As an API consumer, I want a stable error code and a readable explanation so I can handle failures consistently.
- **Flow and rules** — The API returns the appropriate HTTP status and a Problem Details body. The client can branch on `code` and show `detail`.

### Show field validation feedback

- **User story** — As a user submitting a form, I want a message for each invalid field so I can correct my input.
- **Flow and rules** — A field validation failure returns `400` with `VALIDATION_ERROR`. The client uses each error's target to find the field and its message to explain the required correction.

## Frontend requirements

- Show general error details where appropriate. Map validation messages to their target fields and use a form-level fallback if a target has no matching control.
- Use machine-readable codes and rule types for logic.

## Backend requirements

- Use `Content-Type: application/problem+json` for HTTP API errors with bodies. Include `title` (stable short summary), `status` (same as the HTTP status), `detail` (occurrence-specific explanation), `instance` (request path without query parameters), and `code` (stable CampusDesk extension).
- General errors omit `errors`. Malformed JSON can use a general `400` when there is no field-level validation result.
- Field validation returns a nonempty `errors` array. Each entry requires `target` (field path), `type` (stable violated rule such as `NotBlank`), and `message` (readable explanation for that violation). Use qualified paths such as `rows[1].email` for imported records.
- Apply the contract to framework, authentication, authorization, and domain errors. Keep applicable response headers and endpoint-specific status codes. Avoid exposing internal exceptions, secrets, or whether a resource exists when the endpoint intentionally hides that distinction.
- Document both response shapes in OpenAPI and reuse them in endpoint responses.

### General error example

```json
{
  "title": "Resource not found",
  "status": 404,
  "detail": "The requested campus could not be found.",
  "instance": "/api/campuses/KSIT/tickets",
  "code": "RESOURCE_NOT_FOUND"
}
```

### Field validation error example

```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid or missing.",
  "instance": "/api/auth/code",
  "code": "VALIDATION_ERROR",
  "errors": [
    {
      "target": "email",
      "type": "NotBlank",
      "message": "Email is required."
    }
  ]
}
```

## Acceptance criteria

- [ ] General errors use the problem media type and the shared fields. The body status matches the HTTP status and the body omits errors.
- [ ] Field validation returns one or more violations, each containing target, type, and message.
- [ ] OpenAPI documents the shared schemas for general and validation errors.
- [ ] Security and framework failures follow the same contract without exposing sensitive details.

## Dependencies and open questions

- This contract applies to the feature endpoints specified in [#1](01-authentication.md), [#2](02-campus-setup.md), [#4](04-student-access.md), and [#5](05-tickets.md).

[Return to the study plan](README.md)
