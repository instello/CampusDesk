[Course guide](README.md) · Pro 2 · Session 7

# Advanced TypeScript for React

**How does TypeScript keep one shared request function useful for many endpoints?** Trace a successful response first and then a malformed one.

## 2.1 Generic results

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

The caller chooses T. For a code request the caller supplies CodeResponse. For a different endpoint the same reader can return a different shape. Promise describes the waiting and T describes the expected value. The final assertion trusts the contract. It does not inspect runtime JSON.

## 2.2 Utility types

[Source · `src/components/student-form.ts` · lines 15–16](../../src/components/student-form.ts#L15-L16)

```ts
type StudentField = keyof z.infer<typeof studentSchema>;
export type StudentErrors = Partial<Record<StudentField, string[]>>;
```

Read from the inside out. Zod infers the form structure. keyof extracts field names. Record maps each name to an array of strings. Partial lets the form report errors for only the fields that failed. As a design exercise, use Pick to describe a row containing just a ticket ID and subject, or Omit to describe a draft without an ID. Read the [actual model](../../src/api/generated/models/ticketItem.ts) before deciding which fields are optional.

[Source · `src/components/ticket-state.ts` · lines 49–49](../../src/components/ticket-state.ts#L49-L49)

```ts
type Vote = Pick<TicketItem, "id" | "upvotedByCurrentUser">;
```

[Source · `src/components/ticket-state.ts` · lines 64–70](../../src/components/ticket-state.ts#L64-L70)

```ts
// The query chooses a cursor for each page. Filters stay the same across pages.
export function ticketFilters({
  status,
  mine,
}: TicketView): Omit<ListTicketsParams, "cursor"> {
  return { status, view: mine ? "MINE" : "ALL" };
}
```

Pick limits the vote input to two fields. Omit keeps the cursor out of the shared filters. Find [the query function](../../src/components/tickets.tsx#L106-L115) that adds the current page cursor back to the request.

## 2.3 Narrowing and type guards

[Source · `src/api/response.ts` · lines 68–79](../../src/api/response.ts#L68-L79)

```ts
function isViolation(item: unknown): item is Violation {
  return (
    typeof item === "object" &&
    item !== null &&
    "target" in item &&
    typeof item.target === "string" &&
    "type" in item &&
    typeof item.type === "string" &&
    "message" in item &&
    typeof item.message === "string"
  );
}
```

An unknown value might be null or missing keys. This guard checks the object and all three string fields. A true result tells TypeScript that the item is a Violation. Compare the [filter call](../../src/api/response.ts#L53-L63).

## 2.4–2.5 Discriminated unions and API objects

[Source · `src/components/email-sign-in.tsx` · lines 19–19](../../src/components/email-sign-in.tsx#L19-L19)

```tsx
type Step = { name: "email"; email: string } | { name: "code"; email: string };
```

The name field is the discriminator. Both variants carry an address. By comparison, the [ticket response](../../src/api/generated/models/ticketPage.ts) contains nested items and a nullable cursor. A null cursor still permits a non-empty final page.

## 2.6–2.8 Typed hooks and composition

[Source · `src/components/students.tsx` · lines 50–58](../../src/components/students.tsx#L50-L58)

```tsx
  const list = useListStudents(
    campus,
    { page, size, status },
    { query: { retry: false, gcTime: 0 } },
  );
  const create = useCreateStudent();
  const deactivate = useDeactivateStudent();
  const pending = create.isPending || deactivate.isPending;
  const total = list.data?.total ?? 0;
```

Follow [the generated hook signature](../../src/api/generated/platform.ts#L590-L601). TData describes the selected result and TError describes declared failures. The hook combines typed parameters with query options. Compare [useTicketEvents](../../src/components/use-ticket-events.ts). Its campus argument is a string and TypeScript infers a function returning a promise from refresh. Preserve the distinction between missing data and an empty list.

[Source · `src/components/ui/button.tsx` · lines 42–54](../../src/components/ui/button.tsx#L42-L54)

```tsx
function Button({
  className,
  variant = "default",
  size = "default",
  ...props
}: ButtonPrimitive.Props & VariantProps<typeof buttonVariants>) {
  return (
    <ButtonPrimitive
      data-slot="button"
      className={cn(buttonVariants({ variant, size, className }))}
      {...props}
    />
  );
```

The intersection combines primitive button props and styling options. The component handles its variants and forwards remaining props, including click handlers.

## Try it yourself

Read the [validation error test](../../tests/request.test.ts). Predict which array entries survive. Then design a two-field summary type using the ticket model. Does selecting an optional ID make it required?

<details>
<summary>Trainer notes and expected result</summary>

Only the well-formed violation survives. Pick preserves optionality. Ask why an assertion alone could fail to protect the UI from a malformed response. Contrast that assertion with isViolation.

</details>

Previous · [Next.js App Router](pro-01-nextjs.md) | Next · [Advanced React hooks](pro-03-hooks.md)
