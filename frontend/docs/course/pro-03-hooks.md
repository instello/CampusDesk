[Course guide](README.md) · Pro 3 · Session 7

# Advanced React hooks

**When should a component remember a calculation, a function or a state transition?** First identify the work that is actually being repeated.

## 3.1–3.2 useCallback and useMemo

[Source · `src/components/ui/field.tsx` · lines 183–208](../../src/components/ui/field.tsx#L183-L208)

```tsx
  const content = useMemo(() => {
    if (children) {
      return children;
    }

    if (!errors?.length) {
      return null;
    }

    const uniqueErrors = [
      ...new Map(errors.map((error) => [error?.message, error])).values(),
    ];

    if (uniqueErrors?.length === 1) {
      return uniqueErrors[0]?.message;
    }

    return (
      <ul className="ml-4 flex list-disc flex-col gap-1">
        {uniqueErrors.map(
          (error) =>
            error?.message && <li key={error.message}>{error.message}</li>,
        )}
      </ul>
    );
  }, [children, errors]);
```

FieldError uses useMemo to keep the calculated content when children and errors have unchanged identities. Direct children take priority. Otherwise the Map groups errors by message. A single message displays as text and several become a list.

[Source · `src/components/use-ticket-events.ts` · lines 5–11](../../src/components/use-ticket-events.ts#L5-L11)

```ts
export function useTicketEvents(campus: string) {
  const client = useQueryClient();
  // Keep the same handler across renders so opening a dialog cannot reconnect the stream.
  const refresh = useCallback(
    () => client.invalidateQueries({ queryKey: ["tickets", campus] }),
    [client, campus],
  );
```

useCallback keeps refresh stable while the query client and campus stay the same. The effect below depends on refresh. Recreating that callback during every render would close and reopen the stream when a user opens a ticket.

## 3.3 Follow a reducer transition

[Source · `src/components/tickets.tsx` · lines 99–104](../../src/components/tickets.tsx#L99-L104)

```tsx
  const [view, dispatch] = useReducer(ticketReducer, initialTicketView);
  const { status, mine, dialog } = view;
  const creating = dialog.kind === "create";
  const selected = dialog.kind === "detail" ? dialog.id : undefined;
  const key = ["tickets", campus];
  const refresh = useTicketEvents(campus);
```

[Source · `src/components/ticket-state.ts` · lines 23–47](../../src/components/ticket-state.ts#L23-L47)

```ts
type Action =
  | { type: "filter"; status?: ListTicketsStatus }
  | { type: "mine"; checked: boolean }
  | { type: "dialog"; dialog: TicketDialog }
  | { type: "created"; id?: string };

export function ticketReducer(state: TicketView, action: Action): TicketView {
  switch (action.type) {
    case "filter":
      return { ...state, status: action.status };
    case "mine":
      return { ...state, mine: action.checked };
    case "dialog":
      return { ...state, dialog: action.dialog };
    case "created":
      // A new ticket must be visible even if we were viewing resolved tickets.
      return {
        ...state,
        status: undefined,
        dialog: action.id
          ? { kind: "detail", id: action.id }
          : { kind: "closed" },
      };
  }
}
```

The reducer receives the previous view and an action. Start on Resolved with My tickets checked. Opening the new ticket form sets `dialog.kind` to `create`. Cancelling preserves the filter. Successful creation selects the returned ID and clears the status filter so the new ticket can appear. The network call stays in [the mutation](../../src/components/tickets.tsx#L131-L137).

## 3.4 Trace a custom hook

[Source · `src/components/use-ticket-events.ts` · lines 13–23](../../src/components/use-ticket-events.ts#L13-L23)

```ts
  useEffect(() => {
    if (typeof EventSource === "undefined") return;
    const stream = new EventSource(`${getListTicketsUrl(campus)}/events`);
    // Also catch changes between the initial read and subscription or reconnect.
    stream.onopen = refresh;
    stream.onmessage = refresh;
    return () => stream.close();
  }, [campus, refresh]);

  return refresh;
}
```

The hook owns the connection and returns the same refresh callback it attaches to events. The board uses this callback after a successful write too. Run `bun test tests/ticket-state.test.ts` from frontend to verify the state transitions independently of the network.

## Try it yourself

Trace FieldError with two identical messages, then with two different messages. Draw the lifetime of the stream as the user changes campus. Which work should happen before the second connection opens?

<details>
<summary>Trainer notes and expected result</summary>

Duplicate messages become a single message. Different messages produce a list. React runs the old cleanup before starting the new effect. Ask the class why memoizing an event handler would not close an old connection.

</details>

Previous · [Advanced TypeScript for React](pro-02-typescript.md) | Next · [Advanced React Query](pro-04-query.md)
