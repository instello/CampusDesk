[Course guide](README.md) · Pro 4 · Session 8

# Advanced React Query

**Goal** — Explain why the right tickets appear after a filter, vote or update. Demonstrate one failure and recovery. Use local test data.

[Source · `src/components/tickets.tsx` · lines 106–119](../../src/components/tickets.tsx#L106-L119)

```tsx
  const feed = useInfiniteQuery({
    queryKey: [...key, "feed", status, mine],
    initialPageParam: undefined as string | undefined,
    queryFn: ({ pageParam, signal }) =>
      listTickets(
        campus,
        { ...ticketFilters(view), cursor: pageParam },
        { signal },
      ),
    getNextPageParam: (page) => page.nextCursor ?? undefined,
    retry: false,
    gcTime: 0,
    refetchInterval: 30000,
  });
```

The feed requests a page at a time. Compare its key and refresh interval with the selected ticket below.

[Source · `src/components/tickets.tsx` · lines 120–129](../../src/components/tickets.tsx#L120-L129)

```tsx
  const detail = useQuery({
    queryKey: [...key, "detail", selected],
    queryFn: selected
      ? ({ signal }) => getTicket(campus, selected, { signal })
      : skipToken,
    retry: false,
    gcTime: 0,
    refetchInterval: (query) =>
      query.state.data?.status === "OPEN" ? 5000 : false,
  });
```

## 4.1–4.7 Read the ticket board

Open [tickets.tsx](../../src/components/tickets.tsx) beside the browser. Search for the identifiers below. Read the query keys aloud before inspecting network activity.

| Topic | Trainer prompt and expected observation |
| --- | --- |
| 4.1 Caching | Find `feed`. The key includes campus, feed, status and mine. Changing a filter selects a different cache entry. `gcTime: 0` discards inactive entries promptly. The feed also requests a refresh every 30 seconds while active under normal foreground conditions. |
| 4.2 Pagination | Compare numbered pages with a cursor. `useInfiniteQuery` keeps multiple pages under one key. `nextCursor` tells the next call where to start. Null ends the feed. `flatMap` collects the rows. |
| 4.3 Error boundaries | Compare local detail errors with the platform queue below. Which errors should leave the current screen in place? |
| 4.4 Optimistic updates | Trace the pending vote through previewVote and watch what happens on rejection. |
| 4.5 Parallel queries | With a ticket open, the list and known ticket detail can refresh independently. For a variable number of independent requests, consider `useQueries` instead of calling hooks inside a loop. |
| 4.6 Dependent queries | Find `skipToken`. With no selection or while creating a ticket, there is no detail request. A selected ID enables the request. Open details refresh every five seconds while status is OPEN. |
| 4.7 Invalidation | The prefix `["tickets", campus]` matches that campus's feed and detail keys. Mutations and EventSource messages can trigger refreshes. The effect closes the stream on cleanup. |

[Source · `src/components/tickets.tsx` · lines 138–144](../../src/components/tickets.tsx#L138-L144)

```tsx
  const vote = useMutation({
    mutationFn: (ticket: TicketItem) =>
      setTicketUpvote(campus, ticket.id ?? "", {
        upvoted: !ticket.upvotedByCurrentUser,
      }),
    onSuccess: refresh,
  });
```

### Predict the displayed vote count

[Source · `src/components/tickets.tsx` · lines 156–160](../../src/components/tickets.tsx#L156-L160)

```tsx
  function votes(saved: TicketItem) {
    const item = previewVote(
      saved,
      vote.isPending ? vote.variables : undefined,
    );
```

[Source · `src/components/ticket-state.ts` · lines 51–62](../../src/components/ticket-state.ts#L51-L62)

```ts
// Overlay the intended vote on the latest server data. A stream refresh can
// already include this vote, so compare the flags before changing the count.
export function previewVote(item: TicketItem, pending?: Vote): TicketItem {
  if (!pending?.id || pending.id !== item.id) return item;
  const upvoted = !pending.upvotedByCurrentUser;
  if (Boolean(item.upvotedByCurrentUser) === upvoted) return item;
  return {
    ...item,
    upvotedByCurrentUser: upvoted,
    upvoteCount: Math.max(0, (item.upvoteCount ?? 0) + (upvoted ? 1 : -1)),
  };
}
```

The list and detail panel both use this preview. While the request is pending, the UI shows the intended vote over the latest result. If a fresh read already contains the new vote, the guard prevents a double increment. A failed mutation removes the preview and reveals the latest server count. The cache itself stays untouched.

### Compare failure handling

[Source · `src/app/platform/dashboard.tsx` · lines 22–31](../../src/app/platform/dashboard.tsx#L22-L31)

```tsx
  const queue = useListReviews(undefined, {
    query: {
      retry: false,
      refetchInterval: 30000,
      gcTime: 0,
      // Keep expected access failures inline. Escalate initial server outages.
      throwOnError: (error, query) =>
        !query.state.data && error instanceof ApiError && error.status >= 500,
    },
  });
```

An initial platform queue failure with a server error reaches [the page boundary](../../src/app/error.tsx). Expected access errors remain in the queue UI. Retry resets React Query's error state before the segment renders again.

### Run two independent queries

[Source · `training/ticket-lab/src/App.jsx` · lines 150–163](../../../training/ticket-lab/src/App.jsx#L150-L163)

```jsx
function QueryBoard() {
	const [tickets, rooms] = useQueries({
		queries: [
			{
				queryKey: ["practice"],
				queryFn: () => request("/api/practice"),
				gcTime: 0,
			},
			{ queryKey: ["rooms"], queryFn: () => request("/rooms.json") },
		],
	});
	if (tickets.isError || rooms.isError)
		return <p role="alert">Check the lab API and reload.</p>;
	if (tickets.isPending || rooms.isPending) return <p>Loading…</p>;
```

Open React Query in [the ticket lab](../../../training/ticket-lab/README.md). The rooms and tickets have separate keys and neither needs the other's result. Compare that with the main board's detail query, which waits for a ticket ID.

**Trainer demonstration** — Draw two campus columns. Write one sample feed key and one detail key under each. Circle the keys affected by invalidating the east campus. Open a ticket and compare its ID with the detail URL. Distinguish a long-lived events connection from repeated reads.

## Try it yourself

Open the same campus in two local tabs. Submit a sample ticket in one and look for a `refresh` event followed by a GET in the other. Then change a vote. Voting refreshes the current tab directly. Another tab can pick up the count on a later read, including a poll or reconnect. See the [full ticket walkthrough](../../../docs/flows/tickets.md).

**Failure drill** — Run `bun test tests/ticket-state.test.ts` in frontend. Explain the rejected-vote and live-update cases. Find the busy flag that disables another vote while the first is pending.

<details>
<summary>Trainer notes and expected result</summary>

A vote calls refresh after success. With a rejected vote, three votes briefly become four and return to three on rejection. Ask whether the feed and detail keys start with the same campus prefix. A different campus should stay untouched.

</details>

Previous · [Advanced React hooks](pro-03-hooks.md) | Next · [Forms, components and delivery](pro-05-tools.md)
