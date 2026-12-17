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

The security rules for listing and submitting requests and replying to clarification
questions require a valid setup session. `CampusSessionFilter` resolves the cookie
through `CampusAuthService` and sets the verified email as `Principal.getName()`
with the `CAMPUS_SETUP` role. The request handlers still need to enforce ownership
by looking up requests with that identity. A platform session grants no setup access.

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

## Document API errors

The exception handler returns `ProblemResponse` for general errors and
`ValidationProblemResponse` for field validation errors. Springdoc generates
the schemas from those records.

Use the shared response references when annotating controller methods. For a
`400` that can be caused by malformed JSON or invalid fields, use:

```java
@ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequestProblem")
```

For a status that only returns a general problem, use:

```java
@ApiResponse(responseCode = "404", ref = "#/components/responses/GeneralProblem")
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
