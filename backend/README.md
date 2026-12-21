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
JDK 25, and run `BackendApplication`.

## Tests and continuous integration

The [backend workflow](../.github/workflows/backend.yml) runs on pull requests
and pushes to `main`. To reproduce it, start Docker and run this command from
`backend` with JDK 25. Testcontainers starts isolated PostgreSQL and Redis
instances for integration tests.

```sh
./mvnw --batch-mode --no-transfer-progress -DfailIfNoTests=true clean verify
```

Maven runs the tests and packages the executable Spring Boot JAR in `target/`.
Use `./mvnw test` to run the tests without packaging.

To run just the Redis integration tests, use
`./mvnw -Dtest=AuthStoreTest test`. Testcontainers starts an isolated
Redis instance using Docker. This test class does not use the Compose services.

## Shared accounts and sign-in

For an existing database with `campus_accounts`, stop the old backend and run
[shared-accounts.sql](sql/shared-accounts.sql) once before starting the new version.
Fresh databases use the entity mappings directly. The upgrade preserves campus
account IDs, memberships and review history. Legacy sessions expire without
granting access. All users sign in again after the upgrade.

If the database already has a `students` table without `member_role`, stop the
backend and run [student-membership-role.sql](sql/student-membership-role.sql)
once before restarting. This preserves student profiles and enforces the Student
role on their linked memberships.

### Shared sign-in

[Follow email verification, Redis sessions and workspace selection](../docs/flows/authentication.md).

- Fetch `GET /api/csrf` and keep its cookie. Send the response token in the `X-XSRF-TOKEN` header on every POST, PUT and PATCH.
- Request a six-digit code with `POST /api/auth/code` and a JSON `email`. Local mail goes to [Mailpit](http://localhost:8025).
- Submit `email` and `code` to `POST /api/auth/verify`. Successful sign-in returns 204 and sets one HttpOnly `session` cookie for eight hours.
- Read `GET /api/auth/session` for account ID, verified email, platform access and active campus memberships. A new account can apply for campus setup with no memberships.
- End the current session across CampusDesk with `POST /api/auth/sign-out`.

Codes expire after ten minutes. Resending a code replaces the previous one. Keep
`CAMPUSDESK_SECURE_COOKIE=true` on HTTPS and share the OTP secret across instances.

Disable an account by setting `accounts.active` to false and incrementing its
`version`. To revoke only platform access, update `platform_admins.active` and
increment its version instead. Deactivate individual memberships through
`campus_members.active`. Each protected request checks the current access.

### Format authentication code

From `backend`, run `./mvnw spotless:apply` to format the authentication module and its tests with Google Java Format. Run `./mvnw spotless:check` to check formatting without editing files. The [Spotless configuration](pom.xml) currently includes the `module/auth` packages only.

### Campus tickets

[Trace one ticket from the React form through Spring and PostgreSQL to the student’s screen](../docs/flows/tickets.md).

Use `/api/campuses/{campus}/tickets` with a campus ID or slug and the shared session cookie.

- Students create tickets with POST using `subject` and `description`.
- Students and Campus Admins use GET to list tickets or read a specific `/{ticket}`. Keep the same campus, account and filters when passing `nextCursor` as `cursor`. A null cursor ends the feed.
- Students can use `view=MINE`. Both roles can filter by `status=OPEN` or `status=RESOLVED`.
- Students set their vote with PUT to `/{ticket}/upvote` using a JSON boolean for `upvoted`.
- Campus Admins POST a `summary` to `/{ticket}/resolve`. A second resolution returns 409.

The browser subscribes to `GET /api/campuses/{campus}/tickets/events` with
`EventSource`. Keep proxy buffering and compression off for this stream.
Submission and resolution notifications carry only a refresh signal. The browser
fetches ticket data through the authenticated endpoints. Each backend instance
notifies its own subscribers. Polling covers missed events and changes made
on other instances. The stream reconnects every 25 seconds to recheck access.

### Submit a campus access request

Send `POST /api/campus-access/requests` with the shared session cookie and CSRF header.
The server takes the requester’s verified email from the shared session.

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

Call `GET /api/campus-access/requests` with the shared session cookie. Both submission
and listing use the signed-in representative’s email from Spring Security.
The response contains an `items` array with zero or one request. Each item
includes its ID, campus name and status. Requests awaiting clarification
include the open question, declined requests include the reason, and approved
requests include the campus ID, slug and workspace URL.

### Reply to a clarification

Send `POST /api/campus-access/requests/{request}/reply` with the request UUID,
shared session cookie, CSRF header and a JSON body such as `{"reply":"The principal authorized me."}`.
The owner receives `200 OK` with the request ID and `PENDING_REVIEW` status.
An unavailable request returns `404`. A request without an open clarification returns `409`.

### How Spring and Redis handle sign-in

- `AuthService` sends a single-use code bound to the normalized email and account version using HMAC-SHA256.
- `AuthStore` watches the digest key before comparing the code. A successful Redis transaction consumes the code, writes the account ID and version to a session hash and revokes the previous browser token. Concurrent redemption or resend aborts the transaction.
- `SessionFilter` resolves the active account and current platform privilege. Workspace access additionally requires active membership for the requested campus.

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
- Use `@SecurityRequirement(name = SessionCookies.SESSION)` on session-protected
  controllers or methods to document the cookie and a `401` session error.
  Spring Security enforces access separately.
- Verification returns `401` for an invalid or expired sign-in code.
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

Review decisions require a valid session, an active platform admin grant and
the CSRF token. Submit a question, approval or decline directly to the decision
endpoint. Reviewers do not need another email code.

After approval the representative can open `/api/campuses/{campus}` by ID or
slug using the same session. No second sign-in is necessary.
