# CampusDesk Backend

CampusDesk is a campus help desk where students submit requests, staff resolve
them, and admins manage request categories. The backend uses Java 25, Spring
Boot, Spring Web MVC, Spring Data JPA with Hibernate, and PostgreSQL. The
platform console uses Spring Security and Redis-backed sessions.

## Run locally

Install JDK 25 and Docker with Compose. From this directory, create `.env`
from `.env.example` if you don't already have one. Set `url`, `username`,
and `password` to match your local PostgreSQL instance. Compose publishes
PostgreSQL on port `5432` by default. The local services also include Redis on
`6379`, Mailpit SMTP on `1025`, and the Mailpit inbox on `8025`.

In `.env`, set `CAMPUSDESK_ADMIN_EMAIL` to the email to provision. Set
`CAMPUSDESK_OTP_SECRET` to the output of `openssl rand -hex 32` and
`CAMPUSDESK_SECURE_COOKIE=false` for local HTTP. Startup inserts the normalized
email if it is new. Repeated startups preserve existing access state.

```sh
docker compose up -d --wait
./mvnw spring-boot:run
```

In IntelliJ, open `backend/pom.xml` as a Maven project, set the project SDK to
JDK 25, and run `BackendApplication`. With PostgreSQL running, use
`./mvnw test` to run the backend tests.

To run just the Redis integration tests, use
`./mvnw -Dtest=AuthStoreTest test`. Testcontainers starts an isolated
Redis instance using Docker. This test class does not use the Compose services.

## Platform sign-in

Use an HTTP client to request a sign-in code and retrieve it from
[Mailpit](http://localhost:8025). Start by calling `GET /api/csrf`.
Keep the `XSRF-TOKEN` cookie and send the response's `token` value as
`X-XSRF-TOKEN` on each POST. Call `POST /api/platform/auth/code` with a JSON
`email` field, then `POST /api/platform/auth/verify` with JSON `email` and
`code` fields. Both endpoints allow signed-out callers. The
`platform_session` cookie carries an opaque session ID. Codes expire after
10 minutes and sessions expire after eight hours. Per ten-minute window,
each email can request three codes and submit five verification attempts.
The corresponding IP limits are 30 and 60. Deploy behind a trusted proxy
that supplies the client address if multiple users share the backend's
immediate peer address.

Operators can disable a provisioned admin in PostgreSQL. Incrementing the
access version invalidates outstanding codes and all sessions for that email,
including if the account is later re-enabled.

```sql
UPDATE platform_admins
SET active = false, version = version + 1
WHERE email = 'admin@example.edu' AND active;
```

For HTTPS deployments, keep `CAMPUSDESK_SECURE_COOKIE=true` and set
`CAMPUSDESK_REDIS_URL`, the SMTP settings, and `CAMPUSDESK_MAIL_FROM` for
the deployment. Use the same OTP secret on all backend instances.

### Campus setup authentication

Call `GET /api/csrf` first. Keep the returned cookie and send
the response body's `token` in the `X-XSRF-TOKEN` header on each POST.

| POST path | JSON body | Success |
| --- | --- | --- |
| `/api/campus-access/auth/code` | `{"email":"rep@example.edu"}` | 202 with a confirmation message |
| `/api/campus-access/auth/verify` | `{"email":"rep@example.edu","code":"012345"}` | 204 with an eight-hour HttpOnly `campus_setup_session` cookie |
| `/api/campus-access/auth/sign-out` | None | 204 and the setup cookie expires |

### Submit a campus access request

Send `POST /api/campus-access/requests` with the setup cookie and CSRF header.
The server takes the requester’s verified email from the setup session.
A platform session grants no setup access.

```json
{
  "fullName": "Sam Lee",
  "jobTitle": "Registrar",
  "campusName": "Example Campus",
  "officialWebsite": "https://example.edu",
  "campusLocation": "Bengaluru"
}
```

The first submission returns `201 Created` with the request’s `id` and
`PENDING_REVIEW` status. A valid retry for that email returns `200 OK` with the
same ID and current status. The submitted details stay unchanged.

### List my campus access requests

Call `GET /api/campus-access/requests` with the setup cookie. Both submission
and listing use the signed-in representative’s email from Spring Security.
The response contains an `items` array with zero or one request. Each item
includes its ID, campus name and status. Requests awaiting clarification
include the open question, declined requests include the reason, and approved
requests include the campus ID, slug and workspace URL.

### Reply to a clarification

Send `POST /api/campus-access/requests/{request}/reply` with the request UUID,
setup cookie, CSRF header and a JSON body such as `{"reply":"The principal authorized me."}`.
The owner receives `200 OK` with the request ID and `PENDING_REVIEW` status.
An unavailable request returns `404`. A request without an open clarification returns `409`.

### How Spring and Redis handle sign-in

[EmailAuthService](src/main/java/in/campus/desk/backend/module/auth/EmailAuthService.java)
handles email codes and sessions. Platform sign-in and campus setup each use
separate Redis keys for codes, counters and sessions. A future student sign-in
flow should use its own scope and check eligibility at request and verification time.

[CampusAuthService](src/main/java/in/campus/desk/backend/module/campus/service/CampusAuthService.java)
creates or reuses the campus account after successful verification. The setup
session grants no workspace access.
[AuthService](src/main/java/in/campus/desk/backend/module/platformAuth/AuthService.java)
checks the platform admin's status and access version.

[AuthStore](src/main/java/in/campus/desk/backend/module/auth/AuthStore.java)
handles the Redis keys, expiry, and transactions. Each transaction uses one
Redis connection. `MULTI` begins queuing commands and `EXEC` runs the queued
commands together.

1. **Request a code.** Spring normalizes the email and increments the email
   and IP counters in a Redis transaction. `EXPIRE NX` gives each counter a
   ten-minute expiry if it has none. Later requests keep the original expiry.
   If either count exceeds its limit, Spring responds with
   `429 Too Many Requests`. For an active admin, Spring stores a keyed digest
   in Redis, replacing the previous digest, and queues the code for email.
   The response uses the same confirmation for active, unknown, and disabled
   addresses.
2. **Verify the code.** Spring applies separate verification limits and checks
   the admin in PostgreSQL. It uses `WATCH` on the Redis code key, then reads
   the saved digest and compares it with the digest of the submitted code in
   Java. On a match, it queues commands to create the session, delete the
   code, and revoke any previous session supplied with the request. Redis
   commits the transaction only if the watched key stayed unchanged.
   Spring returns the new token in the `platform_session` cookie. A missing
   or mismatched code, or an aborted transaction, results in `401`.
3. **Use or end the session.** On each protected request, Spring uses the cookie
   to look up the session in Redis, then checks the admin's active status and
   access version in PostgreSQL. Signing out deletes the session key and
   expires the cookie.

If two requests read the same valid code, the first to commit deletes the
code. That changes the watched key, so Redis aborts the second transaction
before it can create another session.

## Folder structure

Java code is **organized by feature**. Each package contains the classes its
feature needs. For example, `user/` contains the controller, service,
repository, and entity. Controllers handle HTTP requests, services contain
business logic, repositories provide database access, and entities describe
persisted data.

```text
backend/
├── src/main/java/in/campus/desk/backend/
│   ├── BackendApplication.java    Spring Boot entry point
│   ├── auth/                      Authentication controller and service
│   └── user/                      User controller, service, repository, and entity
├── src/main/resources/
│   ├── application.yaml           Application and database settings
│   └── db/changelog/              Directory for future Liquibase changelogs
├── src/test/java/                 Backend tests
├── compose.yaml                   Local PostgreSQL, Redis and Mailpit services
├── .env.example                   Template for local database and sign-in settings
├── .mvn/ and mvnw                 Maven Wrapper configuration and launcher
└── pom.xml                        Dependencies and Maven plugin configuration
```

## Document API responses

Use `@Operation` to summarize each endpoint. Give every success status an
`@ApiResponse` description explaining the outcome, including any cookie changes.
For a response with a JSON body, use `useReturnTypeSchema = true` to derive its
schema from the Java return type. For example, a submission can document both
`201` for creation and `200` for a retry.

`ProblemResponseDocumentation` uses an `OpenApiCustomizer` to add shared error
responses with descriptions and `application/problem+json` schemas.

- Operations with a request body get `400` and `415`.
- Write operations get `403` for CSRF or permission failures.
- Use `@SecurityRequirement(name = SessionCookies.CAMPUS_SETUP)` or
  `@SecurityRequirement(name = SessionCookies.PLATFORM)` on session-protected
  controllers or methods to document the cookie and a `401` session error.
  Spring Security enforces access separately.
- Code requests and verification get `429`. Verification also gets a `401`
  for an invalid or expired sign-in code.
- Every operation gets `500` for unexpected server errors.

Explicit endpoint responses take precedence. For a domain-specific failure,
describe the condition and reuse the problem schema.

```java
@ApiResponse(responseCode = "409", description = "This ticket is already closed.",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemResponse.class)))
```

The OpenAPI document at `/v3/api-docs` reserves `VALIDATION_ERROR` for
`ValidationProblemResponse`, which requires a nonempty `errors` array.
Each array entry includes `target`, `type`, and `message`. General errors
use the codes declared in `ProblemCode`. Register a custom code in that enum
before passing it to `ApiProblemException`. HTTP statuses without a matching
code keep their numeric value and use `HTTP_ERROR`.

```java
throw new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT,
        "This ticket is already closed.");
```

With Orval's `output.override.enumGenerationType: "union"`, TypeScript can
narrow `ProblemResponse | ValidationProblemResponse` using
`problem.code === "VALIDATION_ERROR"`.

## Database schema

During early development, Hibernate applies local schema updates on startup
with `spring.jpa.hibernate.ddl-auto=update`. Liquibase dependencies and the
Maven plugin are configured, and Liquibase is disabled at application startup.

Once the first set of V1 workflows is stable, create an initial changelog
covering the current schema in `src/main/resources/db/changelog/`. Verify it
against an empty PostgreSQL database, then enable Liquibase and switch
Hibernate to `ddl-auto=validate`. Add later schema changes as new changesets
alongside the Java code that uses them.

## Campus access review

Platform admins review requests under `/api/platform/campus-access/requests`.
Approval creates the campus and its first Campus Admin membership in one
transaction. Decision emails are sent after commit. Set `CAMPUSDESK_PUBLIC_URL`
to the frontend origin (default `http://localhost:3000`) for workspace links.

The representative's setup session only grants access to their requests.
Opening a workspace requires a separate email code through `/api/auth`.
Spring checks membership for the requested campus at `/api/campuses/{campus}`.
