[Course guide](README.md) · Pro 1 · Session 6

# Next.js App Router

**Goal** — Trace a campus URL through the server and browser. Switch to the CampusDesk frontend. Run `bun dev` from `frontend` with the [backend ready](../../../backend/README.md).

## 1.1–1.4 Build a route map

Next.js is a React framework that adds routing, server rendering and build tooling. Recall React Router's Outlet. In the App Router a layout receives its nested content as `children`.

| Open this file | Ask the class |
| --- | --- |
| [Root layout](../../src/app/layout.tsx) | Which wrapper and fonts apply across pages? |
| [Platform layout](../../src/app/platform/layout.tsx) | Why does the platform subtree have a different font? |
| [Campus page](../../src/app/campuses/%5Bcampus%5D/page.tsx) | In `/campuses/east`, what value does `await params` provide for campus? |
| [Tickets](../../src/components/tickets.tsx) | Where do clicks, local state and subscriptions begin? |

Pages and layouts are Server Components by default. The campus page awaits workspace data before rendering. A `"use client"` entry creates a boundary for interactive React code. Pass serializable data such as a campus slug across it.

[Source · `src/app/layout.tsx` · lines 8–24](../../src/app/layout.tsx#L8-L24)

```tsx
export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html
      suppressHydrationWarning
      lang="en"
      className={`${GeistSans.variable} antialiased`}
    >
      <body>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
```

[Source · `src/app/campuses/[campus]/page.tsx` · lines 21–28](../../src/app/campuses/%5Bcampus%5D/page.tsx#L21-L28)

```tsx
export const metadata = { title: "Campus workspace | CampusDesk" };
type Props = { params: Promise<{ campus: string }> };
async function Workspace({ params }: Props) {
  const { campus } = await params;
  if (!/^[a-z0-9-]+$/.test(campus)) notFound();
  try {
    const member = await openWorkspace(campus);
    const admin = member.role === "CAMPUS_ADMIN";
```

## 1.5–1.6 Choose where work runs

Open [the lab](../../../training/ticket-lab/README.md). Delete the sample ticket, open Trainer controls and press Restore. The form invokes a Server Action. The action removes the practice cookie so the next read returns the initial rows.

[Source · `training/ticket-lab/app/page.jsx` · lines 3–6](../../../training/ticket-lab/app/page.jsx#L3-L6)

```jsx
async function resetExercise() {
	"use server";
	await resetBoard();
}
```

[Source · `training/ticket-lab/app/page.jsx` · lines 16–18](../../../training/ticket-lab/app/page.jsx#L16-L18)

```jsx
			<form action={resetExercise}>
				<button type="submit">Restore the sample ticket</button>
			</form>
```

A Route Handler accepts ordinary HTTP requests. Compare the read operation with the [write branches](../../../training/ticket-lab/app/api/practice/route.js#L14-L32).

[Source · `training/ticket-lab/app/api/practice/route.js` · lines 3–5](../../../training/ticket-lab/app/api/practice/route.js#L3-L5)

```js
export async function GET() {
	return Response.json(await readBoard());
}
```

[Source · `training/ticket-lab/app/api/practice/route.js` · lines 35–35](../../../training/ticket-lab/app/api/practice/route.js#L35-L35)

```js
export { change as POST, change as PUT, change as DELETE };
```

The main application forwards API requests through [rewrites](../../next.config.ts) to Spring. The lab uses Next.js alone for the practice API.

**Trainer check** — Ask which option already handles OTP. Trace the generated request to Spring. A new Next.js handler is unnecessary for that endpoint.

## 1.7–1.9 Loading, errors and metadata

- Open [platform loading UI](../../src/app/platform/loading.tsx). A route-level loading file supplies a fallback while its content is pending. In [AccountEntry](../../src/components/account-entry.tsx), Suspense puts a fallback around just the session check.
- The root error boundary offers recovery when a page fails to render. The retry button resets query errors and asks Next.js to render again. Compare it with a wrong OTP, which the form handles locally so the user can try again.
- Compare the root title and description with [sign-in metadata](../../src/app/sign-in/page.tsx). Titles identify tabs and can help search engines describe public pages. Keep personal data out of metadata.

[Source · `src/components/account-entry.tsx` · lines 40–42](../../src/components/account-entry.tsx#L40-L42)

```tsx
        <Suspense fallback={<p>Checking your session…</p>}>
          <SessionGate {...props} />
        </Suspense>
```

[Source · `src/app/error.tsx` · lines 6–19](../../src/app/error.tsx#L6-L19)

```tsx
export default function PageError({ retry }: { retry: () => void }) {
  const { reset } = useQueryErrorResetBoundary();
  return (
    <main className="grid min-h-dvh place-content-center gap-4 p-6 text-center">
      <h1 className="text-xl font-semibold">We couldn’t load this page</h1>
      <p role="alert">Try again or return to the home page.</p>
      <Button
        onClick={() => {
          reset();
          retry();
        }}
      >
        Try again
      </Button>
```

[Source · `src/app/page.tsx` · lines 6–11](../../src/app/page.tsx#L6-L11)

```tsx
export const metadata = {
  title: "CampusDesk | Campus support",
  description:
    "Report campus issues, track progress and find help with CampusDesk.",
  robots: { index: true, follow: true },
};
```

Inspect the public home page title, description and robots meta tags. These guide search engines. Spring still decides who may read a campus record.

## 1.10–1.12 Trace a session

[Trace the OTP, cookie and workspace selection together](../../../docs/flows/authentication.md).

**Trainer demonstration** — Start signed out at a valid local campus URL. Use a real fixture slug in place of east. Sign in and return to the same URL. Ask students to mark each step “browser”, “Next.js” or “Spring”.

1. Without a session cookie, Proxy sends the browser to sign-in. When a cookie exists, Next.js calls `openWorkspace` through [serverRequest](../../src/api/server-request.ts). Spring checks the session and membership. A missing session leads to sign-in with a return path.
2. The browser submits the code. Spring establishes the session. Reloading lets Next.js read the cookie and [choose a destination](../../src/account-routing.ts).
3. [Providers](../../src/app/providers.tsx) keeps a QueryClient across renders. The interactive ticket board uses it for the feed and details.

The syllabus calls request interception middleware. Next.js 16 calls the file convention [Proxy](https://nextjs.org/docs/app/api-reference/file-conventions/proxy). The [matcher](../../src/proxy.ts#L18-L27) targets protected page URLs. A recognized return URL alone grants no membership.

[Source · `src/proxy.ts` · lines 4–16](../../src/proxy.ts#L4-L16)

```ts
export function proxy(request: NextRequest) {
  // A cookie can be expired. Always let the page and Spring verify it.
  if (request.method !== "GET" || request.cookies.has("session")) {
    return NextResponse.next();
  }

  const path = safeNext(request.nextUrl.pathname);
  if (!path) return NextResponse.next();

  const response = NextResponse.redirect(new URL(signInUrl(path), request.url));
  response.headers.set("Cache-Control", "private, no-store");
  return response;
}
```

Run `bun test tests/proxy.test.ts` from frontend. Compare a GET with no cookie, a request with an unverified cookie and a POST. The first redirects early. The other two continue to the normal route checks. The cookie's presence alone cannot prove identity or membership.

[Source · `src/api/server-request.ts` · lines 9–22](../../src/api/server-request.ts#L9-L22)

```ts
  const backend = process.env.BACKEND_URL ?? "http://127.0.0.1:8080";
  const headers = new Headers(options.headers);
  // A server-side fetch has no browser cookie jar. Forward only the session.
  const session = (await cookies()).get("session");
  if (session)
    headers.set("cookie", `session=${encodeURIComponent(session.value)}`);

  const response = await fetch(`${backend}${path}`, {
    ...options,
    headers,
    cache: "no-store",
    redirect: "error",
  });
  return readResponse<T>(response);
```

[Source · `src/app/providers.tsx` · lines 6–19](../../src/app/providers.tsx#L6-L19)

```tsx
export function Providers({ children }: { children: React.ReactNode }) {
  const [client] = useState(() => new QueryClient());
  return (
    <ThemeProvider
      attribute="class"
      defaultTheme="system"
      enableSystem
      disableTransitionOnChange
      storageKey="campusdesk-theme"
    >
      <QueryClientProvider client={client}>{children}</QueryClientProvider>
    </ThemeProvider>
  );
}
```

## 1.13 Plan a Vercel preview

**Trainer-led planning exercise** — Using the [Vercel monorepo guide](https://vercel.com/docs/monorepos), identify the repository and set the project root to `frontend` on paper. Plan a reachable HTTPS Spring service and set `BACKEND_URL` consistently for build and runtime. A hosted preview cannot reach a laptop through its own loopback address. Run `bun run build` locally before an approved preview. Test sign-in, reload and sign-out against demonstration data. No deployment is required for the lab.

## Try it yourself

Draw two paths, one with a valid session and one without. Label the first protected read, the loading fallback and the location of the QueryClient. Inspect the tab title after navigation.

<details>
<summary>Trainer notes and expected result</summary>

A correct drawing places the initial workspace check on the server and the interactive feed in the client. Ask why the browser Network tab cannot show the direct server-to-Spring request.

</details>

Previous · [Introduction to TypeScript](beginner-07-typescript.md) | Next · [Advanced TypeScript for React](pro-02-typescript.md)
