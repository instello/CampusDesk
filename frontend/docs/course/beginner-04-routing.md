[Course guide](README.md) · Beginner 4 · Session 2

# Routing and navigation

**What decides which page opens after sign-in?** Separate the URL, the component that handles it and the rule that chooses the next destination.

## 4.1 Create a route

CampusDesk uses Next.js App Router. The syllabus also introduces React Router. Use this comparison to translate the concepts between them.

| React Router concept | CampusDesk equivalent |
| --- | --- |
| Route with an element | [src/app/sign-in/page.tsx](../../src/app/sign-in/page.tsx) handles /sign-in |
| Link with a to prop | Next.js Link with href |
| Path parameter such as :campus | Folder named [campus] under [campuses](../../src/app/campuses) |
| Parent route with Outlet | Layout rendering children |

### Run the React Router example

Open [the ticket lab](../../../training/ticket-lab/README.md). The index route renders the board. Selecting a ticket changes the URL to /tickets/1 for the sample ticket. The same Board component reads the id through useParams. The parent keeps the navigation visible.

[Source · `training/ticket-lab/src/App.jsx` · lines 173–183](../../../training/ticket-lab/src/App.jsx#L173-L183)

```jsx
export default function App() {
	return (
		<Routes>
			<Route element={<Layout />}>
				<Route index element={<Board />} />
				<Route path="tickets/:id" element={<Board />} />
				<Route path="query" element={<QueryBoard />} />
			</Route>
		</Routes>
	);
}
```

[Source · `training/ticket-lab/src/App.jsx` · lines 13–31](../../../training/ticket-lab/src/App.jsx#L13-L31)

```jsx
function Layout() {
	const openOnly = useView((state) => state.openOnly);
	const toggle = useView((state) => state.toggle);
	return (
		<main>
			<h1>CampusDesk · Ticket lab</h1>
			<p>Practice only. Use fictional subjects.</p>
			<nav>
				<Link to="/">Home</Link>
				<Link to="/query">React Query</Link>
				<a href="http://127.0.0.1:3100">Trainer controls</a>
				<label>
					<input type="checkbox" checked={openOnly} onChange={toggle} /> Open
					only
				</label>
			</nav>
			<Outlet />
		</main>
	);
```

Click React Query, use Back, then reload a ticket link. Identify the parent Outlet and the component that replaces its contents.

## 4.2–4.3 Navigation links

[Source · `src/app/page.tsx` · lines 23–27](../../src/app/page.tsx#L23-L27)

```tsx
        <ThemeToggle />
        <Link href="/sign-in" className="text-sm font-semibold hover:underline">
          Sign in
        </Link>
      </header>
```

Link lets Next.js navigate within the application. The home header and setup link serve the same purpose as a Home, About and Contact navbar. Find the logo link back home on [the account page](../../src/components/account-entry.tsx#L31-L39).

## 4.4 Carry information between pages

[Source · `src/account-routing.ts` · lines 52–65](../../src/account-routing.ts#L52-L65)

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

Follow the [complete sign-in flow](../../../docs/flows/authentication.md) to see how Spring supplies the workspace entries.

A URL like `/sign-in?next=/setup` carries a requested destination. The function checks the path first. Without a recognized path, one destination opens directly, several show the chooser and zero trigger a setup lookup. A safe URL still requires permission at the destination.

## 4.5 Nested layouts

[Source · `src/app/platform/layout.tsx` · lines 9–12](../../src/app/platform/layout.tsx#L9-L12)

```tsx
export const metadata = { title: "CampusDesk | Platform admin" };
export default function Layout({ children }: { children: React.ReactNode }) {
  return <div className={dmSans.className}>{children}</div>;
}
```

Both the platform dashboard and a request review appear inside this platform layout and the root layout. The child changes and the platform font wrapper remains.

## Try it yourself

Run `bun test tests/account-routing.test.ts` from frontend. Predict the result for two memberships, then add a valid next value of /setup on paper. Compare with the [routing tests](../../tests/account-routing.test.ts).

<details>
<summary>Trainer notes and expected result</summary>

First show the two links on the home page. With two memberships, expect /workspaces. With an explicit /setup, expect /setup. An external URL fails validation and automatic routing takes over. Ask why forwarding an arbitrary next value would be risky.

</details>

Previous · [Styling with Tailwind CSS](beginner-03-tailwind.md) | Next · [React hooks](beginner-05-hooks.md)
