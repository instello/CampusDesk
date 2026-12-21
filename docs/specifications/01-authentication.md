[Feature specifications](README.md) · [GitHub issue #1](https://github.com/instello/CampusDesk/issues/1) · Closed as completed

# Shared account authentication, sessions and platform admin access

## Study guide · Sessions 1–3 and 6

[Follow email verification through workspace selection](../flows/authentication.md).

The current flow uses shared email verification. Student access comes from an active membership created by a Campus Admin.

**Predict the outcome** — A student belongs to two campuses. Where does sign-in take them with no return path?

<details>
<summary>Check your reasoning</summary>

Expect `/workspaces`. Now try a valid `/setup` return path and explain why it takes priority.

</details>

### Trace the requirement in CampusDesk

- [Frontend · email-sign-in.tsx](../../frontend/src/components/email-sign-in.tsx)
- [Backend · AuthController.java](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthController.java)
- [Test · checksCurrentAccountAndAccessVersionOnEachRequest](../../backend/src/test/java/in/campus/desk/backend/module/auth/AuthServiceTest.java)

From `backend/` with Docker running, try this focused test.

```sh
./mvnw -Dtest=AuthServiceTest#checksCurrentAccountAndAccessVersionOnEachRequest test
```

## Problem and outcome

CampusDesk users sign in once with a verified email. The same account can request a workspace, hold different roles across campuses and have independently provisioned platform access.

## Scope

- **In scope** — Shared email verification, account and session lifecycle, first platform admin provisioning and platform authorization.
- **Out of scope** — Platform admin management UI and the campus workflows described in [#2](02-campus-setup.md), [#3](03-staff-invitations-archived.md) and [#4](04-student-access.md).

## Functional requirements

### Provision platform access

- **User story** — As a deployment operator, I want to provision the first platform admin with an approved email so the platform has an authorized administrator.
- **Flow and rules** — Provision or reuse the account by normalized email and grant platform access explicitly. Only operator provisioning can grant this privilege. Provisioning alone does not verify the email.

### Sign in with an email code

- **User story** — As a platform admin, I want to request and verify a one-time code so I can enter the platform console.
- **Flow and rules** — All entry points lead to `/sign-in`. Allow a first-time user to verify an email before joining a campus. Return to the requested destination after verification and check access there. An existing valid session skips sign-in.

### End platform access

- **User story** — As a platform admin, I want to sign out so my current session ends.
- **Flow and rules** — Sign-out ends the current session across CampusDesk. Disabling the account invalidates all its sessions and outstanding codes. Revoking platform privileges blocks platform operations immediately while preserving unrelated campus access.

## Frontend requirements

- Use `/` as a public landing page with **Sign in** and **Set up your campus**. Keep sample student data and role selection off this page.
- Use `/sign-in` for all email and code entry. Redirect legacy `/platform/sign-in` links there. A valid session skips the form.
- Preserve the requested destination in `next` when a protected page requires authentication. Accept only known internal routes and valid route parameters. Ignore external, ambiguous and malformed values. Recheck authorization at the destination. Show access denied for a signed-in account without access.
- With no valid return path, count each active campus membership and the platform grant as one destination using `GET /api/auth/session`.
  - Open `/platform` directly for platform-only access or `/campuses/{campus}` for a single campus.
  - For two or more destinations, open `/workspaces`. Show the signed-in email, workspace names, roles, campus setup and sign-out. Include the platform console only for a platform admin.
  - With no destinations, use `GET /api/campus-access/requests`. Open `/setup` for an existing request or `/getting-started` for a new account. Explain how to contact a Campus Admin and offer campus setup.
- Offer **Switch workspace** in the account menu when multiple destinations are available. Switching preserves the session. Signing out returns to the public landing page.

- Provide email and code steps with loading states, a resend control, and feedback for invalid or expired codes.
- Redirect signed-out users who open protected platform pages to sign-in. Show access denied to signed-in users without platform admin access.
- Provide sign-out across the application. Refresh session details after approval or a membership change. Keep the code form mounted when users switch tabs to read their email.

## Backend requirements

- Use a shared authentication service and session filter. Resolve the account from the session and check current privileges in PostgreSQL on each protected request. Ignore client-supplied roles.
- Require a valid session and active platform admin privileges on every protected platform API request. Return `401` for a missing or invalid session and `403` for an authenticated user without platform access.

### PostgreSQL entities

- **`Account` (`accounts`)** — UUID, unique trimmed lowercase email (up to 254 characters), verification timestamp, active flag, access version and timestamps. Create or reuse the account on successful verification. Handle concurrent verification without duplicate accounts.
- **`PlatformAdmin` (`platform_admins`)** — Unique account FK, active flag and version. Require an active grant for platform access. Check the current grant on every review request. The signed-in administrator can review campuses without another email code.
- **`CampusMember` (`campus_members`)** — Campus FK, account FK, role, membership status and timestamps. Enforce uniqueness on `(campus_id, account_id)`. Roles are `CAMPUS_ADMIN`, `STAFF` and `STUDENT`. A platform grant conveys no campus membership.
- Migrate existing identities by normalized email. Preserve membership, requester and reviewer links and existing access restrictions. Retire legacy session cookies and require fresh sign-in at cutover.

### Redis sign-in codes

- Bind each six-digit code to the normalized email, purpose and applicable context. Use an HMAC-SHA256 digest with the server secret and a 10-minute expiry. Resending replaces the previous code. Keep only one outstanding challenge per email and purpose.
- Do not throttle code requests or verification attempts by email or IP address.
- For ordinary sign-in, use a Redis transaction to check the watched challenge, consume it once, issue a session and revoke the browser’s previous token. Reject concurrent replay.

### Redis sessions

- Generate an opaque token from 32 random bytes encoded as unpadded Base64 URL text. Set one HttpOnly `session` cookie with path `/`. Keep CSRF protection on mutations.
- Store a Redis hash at `campusdesk:{auth}:sessions:{token}` with account ID and account access version for eight hours. Reject inactive accounts and stale versions. Read current memberships and grants on demand.
- Sign-out deletes the current session and clears its cookie. Account disablement increments the account access version so reactivation cannot revive older sessions.

## Endpoints

All API errors follow the shared RFC 9457 contract in [#6](06-api-errors.md). General errors use the base Problem Details fields. Field validation errors add an `errors` array with `target`, `type`, and `message` on every entry.

1. **Request a shared sign-in code** — `POST /api/auth/code`

   Send a code for a new or active account. Return the same confirmation for disabled accounts without sending a code.

   - **Inputs** — JSON body with `email`.

     Example request body

     ```json
     {
       "email": "admin@example.edu"
     }
     ```

   - **Success responses** — `202 Accepted` with a generic confirmation. Examples

     ```json
     {
       "message": "If eligible, you will receive a sign-in code."
     }
     ```
   - **Error responses**
     - `400` — malformed input.

2. **Verify a shared sign-in code** — `POST /api/auth/verify`

   Verify the code for the submitted email. Memberships determine which campuses the account can access.

   - **Inputs** — JSON body: required `email` and `code` (strings).

     Example request body

     ```json
     {
       "email": "admin@example.edu",
       "code": "123456"
     }
     ```

   - **Success responses** — `204 No Content`. Sign-in sets the HttpOnly `session` cookie.
   - **Error responses**
     - `400` — malformed input.
     - `401` — unsuccessful verification.

3. **Sign out of CampusDesk** — `POST /api/auth/sign-out`

   Revoke the current shared session and clear its cookie.

   - **Inputs** — Cookie: current `session`. No request body.
   - **Success responses** — `204 No Content`. Empty body. Revoke the current session and clear the cookie. Example header: `Set-Cookie: session=; Max-Age=0; HttpOnly`.
   - **Error responses** — None specific to this endpoint.

4. **Read the current account** — `GET /api/auth/session`

   - **Inputs** — HttpOnly `session` cookie. No campus or role parameter.
   - **Success** — `200 OK` with current platform access and active memberships. An empty membership list is valid.

     ```json
     {
       "id": "a280db6d-a3b2-4a34-a2d7-bc2d25878c07",
       "email": "admin@example.edu",
       "platformAdmin": true,
       "memberships": [
         {
           "campusId": "341c177a-633b-4afd-b411-e099ae3ff37e",
           "campusName": "Example College",
           "slug": "example-college",
           "role": "CAMPUS_ADMIN"
         }
       ]
     }
     ```

   - **Errors** — `401` for missing, invalid, revoked or expired sessions. A disabled account cannot use an existing session.

## Acceptance criteria

- [ ] A single destination opens directly. Multiple campuses or a campus plus the platform console open the selector.
- [ ] An account with no workspace sees its existing setup request or getting-started guidance.
- [ ] Signed-out visitors resume valid protected links after verification. Invalid return paths fall back to normal routing and cannot redirect outside CampusDesk.
- [ ] A user can switch workspaces without entering another code.

- [ ] An active provisioned admin can sign in with a valid code and reach the platform console.
- [ ] First-time verification creates a single account with no privileges. Repeat verification reuses it. Disabled accounts cannot sign in.
- [ ] Expired, used and superseded codes fail. Repeated requests and verification attempts do not trigger a rate-limit response.
- [ ] Users without an active platform grant cannot access platform APIs. Authorized campus reviews never send or require another sign-in code.
- [ ] One account can have different roles across campuses. Revoking one membership or the platform grant affects only that access.
- [ ] Sign-out ends the current session across all areas. Disabling the account blocks every session.

## Dependencies and open questions

- Configure an email delivery service for one-time codes.

[Return to the study plan](README.md)
