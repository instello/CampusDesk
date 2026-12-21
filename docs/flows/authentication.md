[Project flows](README.md) · [Course sessions 1–3 and 6](../../frontend/docs/course/README.md) · [Authentication requirements](../specifications/01-authentication.md)

# From email verification to a workspace

Maya is a student at East College and a staff member at West College. When she signs in from the home page, she sees **Choose a workspace**. When she follows a link to East College while signed out, the same sign-in form takes her straight there. Where does the decision happen?

## 1. Keep track of the original page

For a signed-out visit to `/campuses/east`, the [Next.js proxy](../../frontend/src/proxy.ts) sends Maya to `/sign-in?next=/campuses/east`. The `next` value is a bookmark. Opening `/sign-in` directly leaves it empty.

The [sign-in page](../../frontend/src/app/sign-in/page.tsx) delegates to [SessionGate](../../frontend/src/components/account-entry.tsx#L53-L77). It asks Spring for the current session. A 401 on the sign-in page shows the email form. A valid session can skip both forms. Other API failures show a retry message.

| Request | Who makes it | Successful result |
| --- | --- | --- |
| POST `/api/auth/code` | Browser | 202 with a generic acknowledgment |
| POST `/api/auth/verify` | Browser | 204 with a session cookie |
| GET `/api/auth/session` | Next.js server | 200 with the verified identity, platform access and active campus memberships |
| POST `/api/auth/sign-out` | Browser | 204 with an expired cookie |

The [browser request helper](../../frontend/src/api/request.ts) first fetches `/api/csrf` for writes and sends the token in `X-XSRF-TOKEN`. The one-time password (OTP) comes from the email. The session cookie lets Spring recognize later requests.

## 2. Request the six-digit code

The [email form](../../frontend/src/components/email-sign-in.tsx#L49-L65) validates the address, trims it and waits for the request to succeed before showing the code form. [AuthController](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthController.java) validates the JSON and delegates to Spring’s service.

[Source · `backend/src/main/java/in/campus/desk/backend/module/auth/AuthService.java` · lines 38–46](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthService.java#L38-L46)

```java
  public void requestCode(String email) {
    String normalized = normalize(email);
    var version = accessVersion(normalized);
    if (version.isEmpty()) return;

    String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
    store.saveCode(normalized, encoder.encode(normalized, version.get(), code));
    mailer.sendOneTimeCodeEmail(normalized, code);
  }
```

Spring normalizes the email by trimming and lowercasing it. A new email starts at account version zero. An inactive account has no eligible version, so the method returns early. Both cases get the same acknowledgment. A 202 alone cannot tell Maya whether mail arrived.

[AuthStore](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthStore.java#L18-L30) saves a digest, a value used to check the submitted code, in Redis for ten minutes. [AuthMailer](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthMailer.java) sends the digits by email. Requesting another code replaces the stored digest and restarts the timer.

## 3. Verify once and establish a session

The [validation schema](../../frontend/src/components/sign-in-validation.ts) keeps the digits as text so a leading zero survives. The [code form](../../frontend/src/components/email-sign-in.tsx#L138-L181) submits the email and code together. A successful resend clears the input. A failed resend leaves the typed digits available. Changing the address discards the code form.

[Source · `backend/src/main/java/in/campus/desk/backend/module/auth/AuthService.java` · lines 48–66](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthService.java#L48-L66)

```java
  @Transactional
  public String verify(String email, String code, @Nullable String previousToken) {
    String normalized = normalize(email);
    long version = accessVersion(normalized).orElseThrow(AuthService::invalidCode);
    String digest = encoder.encode(normalized, version, code);
    String token = newSessionToken();

    // Redis calls the account lookup only after the submitted code matches.
    boolean verified =
        store.redeemCode(
            normalized,
            digest,
            version,
            token,
            previousToken,
            () -> verifyAccountAndGetId(normalized));
    if (!verified) throw invalidCode();
    return token;
  }
```

Read the arrow `() -> verifyAccountAndGetId(normalized)` as “run this step later”. Generating a candidate token alone gives it no access. Follow [redeemCode](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthStore.java#L56-L90) in order.

1. Redis watches the code key. If the stored value is missing or the submitted code fails the comparison, verification stops before the account callback runs.
2. On a match, the callback calls [verifyEmail](../../backend/src/main/java/in/campus/desk/backend/module/auth/AccountRepository.java) in PostgreSQL. It creates a verified account or marks an existing active account verified. It then returns the active account ID. Campus membership is assigned separately.
3. Redis queues the account ID and version under the new session, sets an eight-hour expiry, removes the previous session supplied by this browser if valid, and deletes the code.
4. Redis applies those changes together only if the watched code stayed unchanged. If another request used or replaced the code, verification fails and the Spring exception rolls back the database work. The Redis transaction and Spring database transaction are separate.

[SessionCookies](../../backend/src/main/java/in/campus/desk/backend/module/auth/SessionCookies.java) sends the token in an HttpOnly `session` cookie. The 204 response has no workspace data. This explains the reload in the browser.

[Source · `frontend/src/components/email-sign-in.tsx` · lines 159–165](../../frontend/src/components/email-sign-in.tsx#L159-L165)

```tsx
      try {
        await check.mutateAsync(value.code);
        // Reload the same URL so SessionGate sees the new cookie and the original next parameter.
        window.location.reload();
      } catch (error) {
        setError(signInError(error, "verify"));
      }
```

## 4. Reload and read current access

Reloading preserves `next`. Next.js makes the session request on the server, so the browser’s Network panel may show a page request without a separate `/api/auth/session` row.

[Source · `frontend/src/api/server-request.ts` · lines 11–14](../../frontend/src/api/server-request.ts#L11-L14)

```ts
  // A server-side fetch has no browser cookie jar. Forward only the session.
  const session = (await cookies()).get("session");
  if (session)
    headers.set("cookie", `session=${encodeURIComponent(session.value)}`);
```

[SessionFilter](../../backend/src/main/java/in/campus/desk/backend/module/auth/SessionFilter.java) reads the cookie. [sessionEmail](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthService.java) uses Redis to find the account ID and version, then checks that the database account is active, verified and still at that version. The [session response](../../backend/src/main/java/in/campus/desk/backend/module/auth/dto/SessionResponse.java) includes the current platform grant and [active memberships](../../backend/src/main/java/in/campus/desk/backend/module/auth/AuthService.java#L123-L140).

If West College deactivates Maya’s membership, her next session read can still return East College. Her browser does not need a new code just to refresh the list.

## 5. Choose the next page

[Source · `frontend/src/components/account-entry.tsx` · lines 59–61](../../frontend/src/components/account-entry.tsx#L59-L61)

```tsx
    account = await session();
    entries = destinations(account);
    target = await chooseDestination(entries, next, hasSetupRequest);
```

[destinations](../../frontend/src/account-routing.ts#L26-L50) creates one entry for platform access, if granted, and one per complete membership. A campus link uses its slug or falls back to its ID. The chooser renders the same list that the routing function counts.

[Source · `frontend/src/account-routing.ts` · lines 52–65](../../frontend/src/account-routing.ts#L52-L65)

```ts
export async function chooseDestination(
  entries: readonly WorkspaceEntry[],
  next: unknown,
  hasSetupRequest: () => Promise<boolean>,
) {
  const requested = safeNext(next);
  if (requested) return requested;

  if (entries.length > 1) return "/workspaces";
  if (entries.length === 1) return entries[0].href;

  // Only accounts without a workspace need this extra API call.
  return (await hasSetupRequest()) ? "/setup" : "/getting-started";
}
```

Read from the top and stop at the first matching rule.

| Condition | Result |
| --- | --- |
| Recognized `next`, even with several entries | Follow that internal path first |
| Two or more entries | `/workspaces` lists names and roles |
| One entry | Open its campus or `/platform` directly |
| No entries and a setup request exists | `/setup` shows request status |
| No entries and no setup request | `/getting-started` shows onboarding |

The last two rows alone need [listMyRequests](../../frontend/src/components/account-entry.tsx#L48-L51). [safeNext](../../frontend/src/account-routing.ts#L3-L20) ignores external or ambiguous destinations. A recognized path still goes through the destination’s access checks. For example, the [campus page](../../frontend/src/app/campuses/%5Bcampus%5D/page.tsx) calls [WorkspaceService.open](../../backend/src/main/java/in/campus/desk/backend/module/campus/service/WorkspaceService.java), which requires an active membership and returns 403 if it is missing.

## 6. Handle errors and sign out

| What happened | What to look for |
| --- | --- |
| Malformed email or code | Form validation or a server 400 |
| Wrong, replaced, expired or already used code | Verification returns 401. Try the latest code or request another. |
| Missing or invalid CSRF token | The write returns 403. Check the CSRF request and header. |
| Session expired | A session read returns 401. The protected page can redirect back to sign-in. |

[Sign out](../../frontend/src/components/sign-out.tsx) calls the shared sign-out endpoint. Spring deletes the current Redis session and expires the cookie. The browser returns home. Selecting another campus while signed in uses the existing session and the [account menu](../../frontend/src/components/account-menu.tsx).

## Try it locally

1. [Run CampusDesk](../../README.md#getting-started) and use a local test account. Request a code, then resend once. Open [Mailpit](http://localhost:8025) and use the latest message.
2. In Network, find the 202, the 204 and the page reload. Avoid sharing codes or cookie values in class.
3. Predict Maya’s destination with both memberships, then with East alone, then with neither and no setup request. Repeat with `next=/setup`.
4. From `frontend`, run `bun test tests/sign-in-validation.test.ts tests/account-routing.test.ts`. From `backend` with Docker running, run `./mvnw -Dtest='Auth*Test' test`.

<details>
<summary>Trainer notes and expected results</summary>

Maya gets `/workspaces`, `/campuses/east`, then `/getting-started`. The explicit setup link takes priority in all three cases. Ask students to point to the early return that skips the setup lookup.

Compare the [Redis tests](../../backend/src/test/java/in/campus/desk/backend/module/auth/AuthStoreTest.java), the [membership change test](../../backend/src/test/java/in/campus/desk/backend/module/auth/AuthServiceTest.java) and the [routing tests](../../frontend/tests/account-routing.test.ts). They answer three separate questions. Can a code create two sessions? Which grants does a session return now? Which screen follows from those grants?

</details>

[Next · Campus review](campus-review.md)
