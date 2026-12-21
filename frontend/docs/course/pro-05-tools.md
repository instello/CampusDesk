[Course guide](README.md) · Pro 5 · Session 8

# Forms, components and delivery

**How do we decide whether to add a library or reuse existing code?** Start with a feature the class already knows, the email form.

## 5.1–5.5 Decide when another tool helps

Use [the ticket lab](../../../training/ticket-lab/README.md) for the first two examples. Then switch to the CampusDesk frontend.

### 5.1 Share a view preference with Zustand

[Source · `training/ticket-lab/src/App.jsx` · lines 8–15](../../../training/ticket-lab/src/App.jsx#L8-L15)

```jsx
const useView = create((set) => ({
	openOnly: false,
	toggle: () => set((state) => ({ openOnly: !state.openOnly })),
}));

function Layout() {
	const openOnly = useView((state) => state.openOnly);
	const toggle = useView((state) => state.toggle);
```

Toggle Open only, then switch from Home to React Query. Both screens use [List](../../../training/ticket-lab/src/App.jsx#L34-L36), which reads the same store. A full reload resets the preference. Ticket data stays in the request layer.

### 5.2 Validate a form

[Source · `training/ticket-lab/src/App.jsx` · lines 127–142](../../../training/ticket-lab/src/App.jsx#L127-L142)

```jsx
					<form onSubmit={handleSubmit((data) => save("POST", data))}>
						<label>
							Subject{" "}
							<input
								maxLength={48}
								{...register("subject", {
									required: true,
									pattern: /^(?=.*[A-Za-z0-9])[A-Za-z0-9 .-]+$/,
								})}
							/>
						</label>
						<button disabled={saving}>Add ticket</button>
						{errors.subject && (
							<p role="alert">Use letters, numbers, spaces, dots or hyphens.</p>
						)}
					</form>
```

React Hook Form registers the subject, validates before calling save and exposes field errors. Try submitting an empty subject. Compare the CampusDesk email schema below. The lab uses inline rules and the main form uses TanStack Form with Zod.

### 5.3 Load the creation dialog on demand

[Source · `src/components/tickets.tsx` · lines 35–37](../../src/components/tickets.tsx#L35-L37)

```tsx
const NewTicketForm = dynamic(() => import("./new-ticket-form"), {
  loading: () => <output>Loading ticket form…</output>,
});
```

Open the ticket feed, then New ticket. The [form component](../../src/components/new-ticket-form.tsx) lives in its own module. The dynamic import lets Next.js split the form into a separate chunk. Inspect the Network panel with caching disabled. A chunk may already have been prefetched.

### 5.4 Read the CI workflow

[Source · `.github/workflows/frontend.yml` · lines 25–38](../../../.github/workflows/frontend.yml#L25-L38)

```yml
      - name: Check and build the frontend
        working-directory: frontend
        run: |
          bun install --frozen-lockfile
          bun run lint
          bunx tsc --noEmit
          bun test tests
          bun run build
      - name: Build the classroom board and its Next.js API
        working-directory: training/ticket-lab
        run: |
          bun install --frozen-lockfile
          bun run build
          bun run build:api
```

The [GitHub Actions workflow](../../../.github/workflows/frontend.yml) runs on pull requests and pushes to main. Identify which step catches an invalid prop and which runs the vote rollback test. Deployment is a separate exercise. Follow the [preview checklist](pro-01-nextjs.md#113-plan-a-vercel-preview) with an approved project and backend.

### 5.5 Follow a shared component

Find the button variant and accessible name below. Trace the props through the shared shadcn component.

## Inspect the validation and component layers

[Source · `src/components/sign-in-validation.ts` · lines 4–15](../../src/components/sign-in-validation.ts#L4-L15)

```ts
export const emailSchema = z.object({
  email: z
    .string()
    .trim()
    .pipe(z.email("Enter a valid email address.").max(254)),
});
// Keep the code as text so a leading zero survives submission.
export const codeSchema = z.object({
  code: z
    .string()
    .regex(/^\d{6}$/, "Enter all six digits of your verification code."),
});
```

The email rule trims spaces before validating the address. The code rule accepts six digits. The schema is shared logic. The form decides when to apply it.

[Source · `src/components/email-sign-in.tsx` · lines 49–54](../../src/components/email-sign-in.tsx#L49-L54)

```tsx
  const [error, setError] = useState("");
  const send = useMutation({ mutationFn: requestCodeForEmail });
  const form = useForm({
    defaultValues: { email: initialEmail },
    validators: { onSubmit: emailSchema },
    onSubmit: async ({ value }) => {
```

Find the submit validator and the mutation. The mutation runs after validation. Compare a field error with a request failure by reading [the validation tests](../../tests/sign-in-validation.test.ts).

[Source · `src/components/theme-toggle.tsx` · lines 18–26](../../src/components/theme-toggle.tsx#L18-L26)

```tsx
      <DropdownMenuTrigger
        render={
          <Button
            variant="ghost"
            size="icon-lg"
            aria-label="Change theme"
            title="Change theme"
          />
        }
```

The caller chooses a visual variant and supplies an accessible label for an icon-only control. Compare [the shared button implementation](../../src/components/ui/button.tsx#L42-L55) to see where those options go.

### Release rehearsal

From the CampusDesk `frontend` directory, explain what failure each command catches. Use a separate working copy for the installation and build exercise.

```sh
bun install --frozen-lockfile
bun run lint
bunx tsc --noEmit
bun test tests
bun run build
```

## Try it yourself

Try an incomplete code locally. Observe whether it reaches the network. Tab to the theme control and identify its accessible name. Choose one release check and describe a failure it could catch.

<details>
<summary>Trainer notes and expected result</summary>

A short code fails validation before verification. The icon button is named Change theme. A type check catches incorrect props and the request tests catch a missing CSRF header. Ask which behavior still requires a browser demonstration.

</details>

Previous · [Advanced React Query](pro-04-query.md) | [Final demonstration](README.md#final-demonstration)
