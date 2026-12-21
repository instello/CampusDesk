# CampusDesk frontend

[Trace email sign-in and workspace selection](../docs/flows/authentication.md).

[Follow a ticket from creation to resolution](../docs/flows/tickets.md) with the student and admin screens side by side.

[Start the eight-session React course](docs/course/README.md) for 12 chapter guides with CampusDesk source excerpts, student exercises and expandable trainer notes.

## Run locally

Start the [backend and local services](../backend/README.md) first. From the repository root, run the following commands.

```sh
cd frontend
bun install
bun dev
```

Open [sign-in](http://localhost:3000/sign-in). Use an existing account and find its six-digit code in [Mailpit](http://localhost:8025).

## Run the frontend tests

Write tests in TypeScript under [tests](tests) and name each file `<feature>.test.ts`. Import `test` and `expect` from `bun:test`. From the `frontend` directory, run both checks.

- `bun test tests` runs the test cases.
- `bunx tsc --noEmit` checks types in the application and tests. The `@types/bun` development dependency provides types for Bun’s test functions.

## Follow one sign-in from start to finish

Imagine a student at East College opens `/sign-in`. How does CampusDesk know to send them to `/campuses/east`?

1. **Find the route.** Next.js maps [src/app/sign-in/page.tsx](src/app/sign-in/page.tsx) to `/sign-in`. The page passes its path and any query parameters to `AccountEntry`.
2. **Check the session.** In [account-entry.tsx](src/components/account-entry.tsx), `AccountEntry` displays the page frame. While `SessionGate` waits for Spring to identify the user, React shows “Checking your session…”. A 401 on this page displays `SignInForm`.
3. **Handle input in the browser.** In [email-sign-in.tsx](src/components/email-sign-in.tsx), find the two forms. The first calls `requestCode`. The second calls `verify`. After successful verification, the browser reloads the page so the server can read the new session cookie.
4. **Choose a page.** Back in `SessionGate`, follow `destination` into [account-routing.ts](src/account-routing.ts). With no requested return path and one membership whose slug is `east`, the only link is `/campuses/east`. The server redirects there without fetching setup requests.
5. **Try a second membership.** Now the server sends the student to `/workspaces`. That page reuses `AccountEntry`. When the target matches the current page, `SessionGate` renders `WorkspacePanel` so the student can choose a campus.

### Try it without running Spring

Open [account-routing.test.ts](tests/account-routing.test.ts). Find the test for one destination. Predict what happens if you pass `"/setup"` instead of `undefined` as the second argument to `destination`. Run the test, then undo your edit. The `skipLookup` function throws if routing tries to fetch setup requests unnecessarily.

```sh
bun test tests/account-routing.test.ts
```

## How email verification works

An OTP is a **one-time password**. In CampusDesk it is a six-digit code sent by email. Open [email-sign-in.tsx](src/components/email-sign-in.tsx) and start with `SignInForm`. Its `step` holds the current screen and the email address. Each form owns its own input, so leaving the code screen discards the digits.

| Action | What the browser does | What you see |
| --- | --- | --- |
| Continue | `EmailForm` trims the address and calls `requestCode` with `{ email }` at `POST /api/auth/code`. | A successful response opens `CodeForm`. A failed request leaves the email editable. |
| Verify and sign in | `CodeForm` calls `verify` with `{ email, code }` at `POST /api/auth/verify`. | On success the page reloads with the session cookie. An invalid or expired code leaves the form open for another attempt. |
| Resend code | `resendCode` requests another code for the same address. | Success clears the old input. A failed resend keeps the digits you typed. |
| Change email | React switches back to `EmailForm` without making a request. | The previous email is ready to edit. |

### Trace a submission

1. **TanStack Form** collects the input. Submitting the form calls `form.handleSubmit()`. The two secondary buttons use `type="button"` so clicking them never submits the code.
2. **Zod** checks the input against [the validation rules](src/components/sign-in-validation.ts). For example, `01234` is too short. `012345` passes the format check because the code is a string and keeps its leading zero.
3. **TanStack Query** runs the API call through `mutateAsync`. The form disables its controls while the request is pending. Spring checks whether the code belongs to this email and is still valid. A correctly formatted code can still fail this check.
4. **Next.js** runs `SessionGate` again after a successful reload. Reloading keeps the original URL, including any `next` parameter.

### Try it locally

- Run `bun test tests/sign-in-validation.test.ts` from `frontend` to check the validation rules and error messages without Spring.
- With the app running, open the browser’s Network tab and request a code. Enter five digits and submit. You should see a field error and no request to `/api/auth/verify`.
- Click **Resend code**. Check that the input clears after success, then enter the latest code from Mailpit within ten minutes. Watch for the verification request followed by a page reload.

## Follow an API call

Why does clicking **Continue** once produce two requests? Start with `requestCode({ email })` in [EmailForm](src/components/email-sign-in.tsx). The [generated browser client](src/api/generated/platform.ts) chooses the URL and HTTP method, turns the email object into JSON, and calls [apiRequest](src/api/request.ts).

### Browser writes and CSRF

Cross-site request forgery (CSRF) is a way for another site to trick a browser into making a request with the user's cookies. Spring checks for an additional token on writes. The session cookie identifies the session, while the CSRF token helps Spring check the request. [Spring Security's CSRF guide](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) explains the protection.

1. **Get the token.** Before the POST, `fetchCsrfToken` sends `GET /api/csrf`. Spring returns a JSON object containing `token` and manages the `XSRF-TOKEN` cookie. If this request fails or the token is missing, the POST never runs.
2. **Send the email.** `apiRequest` adds the JSON token to the `X-XSRF-TOKEN` header and sends `POST /api/auth/code`. The browser sends matching cookies automatically. [Next.js rewrites](next.config.ts) forward both requests to Spring.
3. **Read the result.** [readResponse](src/api/response.ts) returns the parsed data or throws an error. Only a successful request moves the student to the code form.

The same token lookup runs before POST, PATCH, PUT and DELETE. A browser GET skips it. Both fetches use the same cancellation signal so cancelling the operation can also stop the token lookup.

### Server reads

When [SessionGate](src/components/account-entry.tsx) calls `session()`, the [generated server client](src/api/generated/server.ts) uses [serverRequest](src/api/server-request.ts). Next.js reads the incoming `session` cookie and forwards it directly to Spring at `BACKEND_URL`. This request runs on the server, so the browser's Network tab won't show a separate GET to Spring. Both request helpers disable caching and share `readResponse`.

### What happens on failure?

A completed HTTP request can still have an error status. `readResponse` checks `response.ok` before deciding how to read the body.

| Result | What the caller receives |
| --- | --- |
| Successful JSON response | Parsed data, such as the account's memberships |
| Success with an empty body | `undefined`, for example after a 204 response |
| HTTP 401 with `UNAUTHORIZED` | An `ApiError` with status 401 and the recognized code. [signInError](src/components/sign-in-validation.ts) turns it into an expired or invalid code message during verification. |
| `VALIDATION_ERROR` | An `ApiError` whose `errors` array keeps field details with a string `target`, `type` and `message` |
| HTML error page or unknown error code | An `ApiError` with the HTTP status and no recognized code |
| Network failure | The original fetch error. There is no HTTP response to parse. |

### Try it in DevTools

Open **Network**, filter by `/api/` and click **Continue** with a valid email. Find the GET and POST in order. Look for the header name `X-XSRF-TOKEN` under the POST's request headers. Keep token and cookie values private. Predict which two requests will appear when you click **Resend code**, then check your prediction.

To explore failures without a running backend, run `bun test tests/request.test.ts`. The [request tests](tests/request.test.ts) replace `fetch` with sample responses. Find the missing-token example and check which URL was called.

### Where to make changes

| Task | Start here |
| --- | --- |
| Change email or code validation | The Zod schemas in [sign-in-validation.ts](src/components/sign-in-validation.ts) |
| Change workspace labels | `destinations` in [account-routing.ts](src/account-routing.ts) |
| Trace a browser request | [request.ts](src/api/request.ts) |
| Trace a server request | [server-request.ts](src/api/server-request.ts) |

The files under `src/api/generated` come from Spring’s OpenAPI description. Regenerate them when the API changes.

## Shared sign-in

Use `/sign-in` for every account. The server honors a validated internal return path first and checks access at the destination. Without a return path it uses the active memberships and platform grant from `GET /api/auth/session`.

- One destination opens directly. Multiple destinations open `/workspaces`.
- With no destinations, a setup request opens `/setup`. Otherwise the user sees `/getting-started`.
- The account menu lets users switch workspaces, open setup or sign out across CampusDesk.
- Run `bun test tests` to check routing and return path validation.

### Platform admin access

1. Start the [backend and local services](../backend/README.md). Use the configured platform admin email and local Mailpit for testing.
2. Run `bun install` and `bun dev` in this directory.
3. Open [/sign-in](http://localhost:3000/sign-in). Request a code and enter the latest six digits from [Mailpit](http://localhost:8025).
4. Open `/platform` to review campus requests. Open a request to see its history, ask a question, approve it, or decline it with a reason. Send questions directly. Confirm approvals and declines in the dialog. All actions use the current admin session.

### Campus setup

Visit `/setup` to verify a representative email, submit a request, track its status, and reply to questions. After approval, open the workspace link directly with the same session.

Next.js proxies `/api/csrf`, `/api/platform/*`, `/api/campus-access/*`, `/api/auth/*`, and `/api/campuses/*` to `http://127.0.0.1:8080`. Set `BACKEND_URL` before starting development or building to change the upstream origin.

### Regenerate the API client

Run `bun run api:generate` with Spring running. Orval reads operations and shared error schemas from `http://127.0.0.1:8080/v3/api-docs`. Set `OPENAPI_URL` to override the schema location. Commit the generated TanStack Query client in `src/api/generated` with any contract changes. Keep transport changes in `src/api/request.ts`.

### Server-side navigation checks

[Next.js Proxy](src/proxy.ts) redirects a protected page GET to sign-in if the session cookie is absent. An existing cookie still needs validation by Spring. Run `bun test tests/proxy.test.ts` to exercise the early redirects.

- Make session and data-dependent navigation decisions in server pages before rendering protected UI. Use Next.js `redirect()` for redirects.
- Import reads for guards from `src/api/generated/server.ts`. Add the required operation IDs to the server target in `orval.config.ts` and run `bun run api:generate` to regenerate both clients.
- The server transport calls Spring directly with the shared session cookie and caching disabled. Set the same `BACKEND_URL` at build and runtime.
- Keep interactive OTP and sign-out mutations in the browser client so Spring can set or clear cookies through the same-origin proxy.
