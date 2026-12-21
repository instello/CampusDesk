[Course guide](README.md) · Beginner 6 · Session 4–5

# API calls, promises and Orval

**Why does one click on Continue make two HTTP requests?** Use the email form as the starting point. Cover sections 6.1–6.2 in session 4 and return to 6.3–6.4 in session 5.

## 6.1 Promises and asynchronous work

[Source · `src/components/email-sign-in.tsx` · lines 50–65](../../src/components/email-sign-in.tsx#L50-L65)

```tsx
  const send = useMutation({ mutationFn: requestCodeForEmail });
  const form = useForm({
    defaultValues: { email: initialEmail },
    validators: { onSubmit: emailSchema },
    onSubmit: async ({ value }) => {
      if (send.isPending) return;
      const email = value.email.trim();
      setError("");
      try {
        await send.mutateAsync(email);
        onSent(email);
      } catch (error) {
        setError(signInError(error, "send"));
      }
    },
  });
```

1. **6.1.1–2** — Sending an email takes time. A promise represents an eventual result. While pending, the user sees a busy state. Fulfillment continues to onSent. Rejection enters catch.
2. **6.1.3** — A promise chain uses then for fulfillment, catch for rejection and finally for cleanup after either outcome. See a real catch below. If the response is HTML, parsing fails and the fallback gives us null.
3. **6.1.4** — To wrap a one-shot callback API in a promise, resolve with the callback's successful value and reject on its error. Here mutateAsync already returns a promise. The [ticket stream](../../src/components/use-ticket-events.ts#L13-L20) can deliver many messages, so a single promise would lose later events.
4. **6.1.5–7** — An async function returns a promise. Await pauses this handler while the browser remains responsive. The try block includes the await so rejection reaches the error handler.

[Source · `src/api/response.ts` · lines 41–43](../../src/api/response.ts#L41-L43)

```ts
async function readApiError(response: Response): Promise<ApiError> {
  // A proxy can return HTML instead of Spring's JSON. Preserve the HTTP status.
  const problem: unknown = await response.json().catch(() => null);
```

### Try the callback and promise versions

In [the ticket lab](../../../training/ticket-lab/README.md), pause wraps the setTimeout callback in a promise. The short delay makes loading visible. The next step starts the ticket and room reads together. Each result keeps its position in the array even if the second request finishes first.

[Source · `training/ticket-lab/src/api.js` · lines 23–26](../../../training/ticket-lab/src/api.js#L23-L26)

```js
// Turn a one-shot browser timer into a promise for the loading-state exercise.
export function pause(milliseconds) {
	return new Promise((resolve) => setTimeout(resolve, milliseconds));
}
```

[Source · `training/ticket-lab/src/api.js` · lines 8–10](../../../training/ticket-lab/src/api.js#L8-L10)

```js
export function loadBoard() {
	return Promise.all([request("/api/practice"), request("/rooms.json")]);
}
```

[Source · `training/ticket-lab/src/App.jsx` · lines 63–82](../../../training/ticket-lab/src/App.jsx#L63-L82)

```jsx
	useEffect(() => {
		let active = true;
		pause(300)
			.then(loadBoard)
			.then(([tickets, rooms]) => {
				if (active) {
					setRows(tickets);
					setRooms(rooms);
				}
			})
			.catch((error) => {
				if (active) setError(error.message);
			})
			.finally(() => {
				if (active) setLoading(false);
			});
		return () => {
			active = false;
		};
	}, []);
```

Stop the lab API and reload. One rejection is enough to enter catch. Finally ends the loading state. The active flag prevents a late response from updating a screen that has already unmounted. Restart the API and reload before continuing.

## 6.2 Fetch and the order of requests

[Source · `src/api/request.ts` · lines 7–26](../../src/api/request.ts#L7-L26)

```ts
export async function apiRequest<T>(
  url: string,
  options: RequestInit = {},
): Promise<T> {
  const headers = new Headers(options.headers);
  const method = options.method?.toUpperCase() ?? "GET";

  if (requiresCsrfToken(method)) {
    const token = await fetchCsrfToken(options.signal);
    headers.set("X-XSRF-TOKEN", token);
  }

  const response = await fetch(url, {
    ...options,
    headers,
    credentials: "same-origin",
    cache: "no-store",
  });
  return readResponse<T>(response);
}
```

**6.1.8–9** — Promise.all can wait for independent operations started together. This POST needs the result of the CSRF GET, so the calls must be sequential. Forgetting await here would give the header a promise instead of a token. Missing a return in a query function loses its data. Missing a catch can leave the user without a useful message.

- **6.2.1–2** — GET reads data. POST submits an action. PUT can set a vote. PATCH updates fields. DELETE requests removal. [The method check](../../src/api/request.ts#L28-L35) covers those four write methods. Support in the helper does not imply a DELETE endpoint exists.
- **6.2.3–4** — The browser sends same-origin cookies. The helper adds the CSRF token as a header. Fetch can fulfill even on HTTP 401. Check ok before treating the body as successful JSON.

[Source · `src/api/response.ts` · lines 31–39](../../src/api/response.ts#L31-L39)

```ts
export async function readResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    throw await readApiError(response);
  }

  // A successful request can have no body, for example a 204 response.
  const body = await response.text();
  return (body ? JSON.parse(body) : undefined) as T;
}
```

- **6.2.5–6** — For manual loading UI, plan four states on paper. Start idle, show a waiting message during the call, show the result on success or a retry message on failure. Clear the waiting state in finally. Compare that plan with [SubmitButton](../../src/components/email-sign-in.tsx#L272-L288), which receives a busy flag from the mutation.

### Practice all four HTTP verbs

[Source · `training/ticket-lab/src/api.js` · lines 12–21](../../../training/ticket-lab/src/api.js#L12-L21)

```js
export function updateBoard(method, data) {
	return request("/api/practice", {
		method,
		headers: {
			"Content-Type": "application/json",
			"X-CampusDesk-Lab": "practice",
		},
		body: JSON.stringify(data),
	});
}
```

In the lab, open Home (GET), add Projector (POST), open the new row, resolve it (PUT) and delete the practice ticket (DELETE). Watch the requests in Network. The [lab handler](../../../training/ticket-lab/app/api/practice/route.js) writes fictional rows to a browser cookie. The practice header identifies this example. CampusDesk uses the CSRF helper above for real writes.

## 6.3 React Query manages request state

[Source · `src/components/tickets.tsx` · lines 108–124](../../src/components/tickets.tsx#L108-L124)

```tsx
  const detail = useQuery({
    queryKey: [...key, "detail", selected],
    enabled: !!selected && !creating,
    queryFn: ({ signal }) => getTicket(campus, selected ?? "", { signal }),
    retry: false,
    gcTime: 0,
    refetchInterval: (query) =>
      query.state.data?.status === "OPEN" ? 5000 : false,
  });

  const create = useMutation({
    mutationFn: (data: SubmitTicket) => submitTicket(campus, data),
    onSuccess: (ticket) => {
      dispatch({ type: "created", id: ticket.id });
      return refresh();
    },
  });
```

| Topic | Manual Fetch | React Query in CampusDesk |
| --- | --- | --- |
| 6.3.1 Query | Call a loader and store the result | useQuery reads detail when a real ticket is selected |
| 6.3.2 Mutation | Track pending and failure yourself | useMutation submits the ticket and runs onSuccess |
| 6.3.3 Key | Decide which data your variable represents | Campus, detail and selected ID identify one result |
| 6.3.4 Cache | Browser HTTP caching depends on policy | QueryClient tracks results in memory. Here inactive details are discarded promptly. |
| 6.3.5 Invalidation | Call the loader again | refresh marks matching campus queries stale so active ones can refetch |

## 6.4 Orval generates the client

Orval reads the Spring OpenAPI contract at the [configured schema URL](../../orval.config.ts#L3). Its browser target generates React Query helpers using Fetch. A custom mutator is the function Orval calls to actually send a request.

[Source · `orval.config.ts` · lines 27–36](../../orval.config.ts#L27-L36)

```ts
    output: {
      target: "./src/api/generated/platform.ts",
      schemas: "./src/api/generated/models",
      client: "react-query",
      httpClient: "fetch",
      baseUrl: "",
      override: {
        mutator: { path: "./src/api/request.ts", name: "apiRequest" },
        fetch: { includeHttpResponseReturnType: false },
      },
```

[Source · `src/api/generated/platform.ts` · lines 1077–1086](../../src/api/generated/platform.ts#L1077-L1086)

```ts
export const requestCode = async (codeRequest: CodeRequest, options?: Parameters<typeof apiRequest>[1]): Promise<CodeResponse> => {

  return apiRequest<CodeResponse>(getRequestCodeUrl(),
  {
    ...options,
    method: 'POST',
    headers: getHeaders({ 'Content-Type': 'application/json' }, options?.headers),
    body: JSON.stringify(codeRequest)
  }
);}
```

The generated function serializes the email object. The handwritten apiRequest adds shared request behavior. The server target generates Fetch functions for a smaller set of reads.

[Source · `orval.config.ts` · lines 6–19](../../orval.config.ts#L6-L19)

```ts
  server: {
    input: {
      target,
      filters: { operationIds: ["session", "openWorkspace", "listMyRequests"] },
    },
    output: {
      target: "./src/api/generated/server.ts",
      client: "fetch",
      baseUrl: "",
      override: {
        mutator: { path: "./src/api/server-request.ts", name: "serverRequest" },
        fetch: { includeHttpResponseReturnType: false },
      },
    },
```

Trace [serverRequest](../../src/api/server-request.ts) to see how it forwards the session. To demonstrate regeneration, use a disposable copy with Spring running and run `bun run api:generate` inside frontend. Compare the diff. Make contract changes at the source.

## Try it yourself

Session 4 — In Network, filter by /api/ and request a code. Record the method and path only. Run `bun test tests/request.test.ts` to see the missing-token case. Session 5 — Trace a ticket creation from mutationFn to refresh. Which data becomes stale?

<details>
<summary>Trainer notes and expected result</summary>

Expect GET /api/csrf followed by POST /api/auth/code. If token retrieval fails, no POST runs. The refresh prefix matches this campus's feeds and details. Ask students to distinguish three jobs. Fetch sends HTTP, React Query manages state and Orval writes typed client code.

</details>

Previous · [React hooks](beginner-05-hooks.md) | Next · [Introduction to TypeScript](beginner-07-typescript.md)
