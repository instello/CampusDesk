[Project flows](README.md) · [Course guide](../../frontend/docs/course/README.md) · Sessions 3, 7 and 8 · [Ticket requirements](../specifications/05-tickets.md)

# Follow a ticket from creation to resolution

A student reports **Projector**. A Campus Admin fixes the problem and writes **Replaced cable**. How does that sentence appear on the student’s screen if the student never clicks Reload?

Follow the same ticket ID down this table. Every path starts with `/api/campuses/{campus}/tickets`, where `campus` is the ID or slug.

| Actor | Request | What changes |
| --- | --- | --- |
| Student | POST to the base path | The server creates an `OPEN` ticket and returns 201. |
| Student or Campus Admin | GET the base path, then GET `/{ticket}` | The list shows a short reference. The detail request uses the full UUID. |
| Student | PUT `/{ticket}/upvote` | A boolean sets the desired vote. The ticket stays open. |
| Campus Admin | POST `/{ticket}/resolve` | The server records the summary, admin and time, then returns the `RESOLVED` detail. |
| Student | GET `/{ticket}` after a refresh signal | The dialog shows the saved resolution. |

## 1. Turn the student’s form into JSON

Open **New ticket**. The browser would normally navigate on submit. `preventDefault()` keeps the page open. The two `name` attributes on the inputs determine which values `FormData` reads.

[Source · `frontend/src/components/new-ticket-form.tsx` · lines 14–23](../../frontend/src/components/new-ticket-form.tsx#L14-L23)

```tsx
  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;

    const fields = new FormData(event.currentTarget);
    onCreate({
      subject: String(fields.get("subject") ?? ""),
      description: String(fields.get("description") ?? ""),
    });
  }
```

Follow `onCreate` to [the dialog](../../frontend/src/components/tickets.tsx). Passing `create.mutate` as a prop lets the form collect fields while the board handles the network request.

[Source · `frontend/src/components/tickets.tsx` · lines 131–137](../../frontend/src/components/tickets.tsx#L131-L137)

```tsx
  const create = useMutation({
    mutationFn: (data: SubmitTicket) => submitTicket(campus, data),
    onSuccess: (ticket) => {
      dispatch({ type: "created", id: ticket.id });
      return refresh();
    },
  });
```

[submitTicket](../../frontend/src/api/generated/platform.ts#L367) builds the POST. The [shared request function](../../frontend/src/api/request.ts#L14-L47) obtains a CSRF token for writes and adds it to the request. The session identifies the user. The body needs only `subject` and `description`.

## 2. Check who can create the ticket

[Source · `backend/src/main/java/in/campus/desk/backend/module/ticket/TicketController.java` · lines 43–49](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketController.java#L43-L49)

```java
    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "New open ticket.", useReturnTypeSchema = true)
    public TicketItem submitTicket(@AuthenticationPrincipal String email, @PathVariable String campus,
                                   @Valid @RequestBody SubmitTicket input) {
        return service.submit(email, campus, input);
    }
```

Spring supplies the signed-in email through `@AuthenticationPrincipal`. `@Valid` checks the [request records](../../backend/src/main/java/in/campus/desk/backend/module/ticket/Tickets.java). Try a subject made of spaces. It can pass the browser’s required check, but the server rejects it with 400 before the service inserts a row.

[Source · `backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java` · lines 31–38](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java#L31-L38)

```java
    public TicketItem submit(String email, String campus, SubmitTicket input) {
        var student = requireWriter(email, campus, STUDENT);
        var id = UUID.randomUUID();
        var reference = "CD-" + id.toString().replace("-", "").substring(0, 12);
        var ticket = tickets.insertOpen(student, id, reference, input);
        events.publishEvent(new TicketEvents.Changed(student.campus()));
        return ticket;
    }
```

Read [requireWriter](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java#L89-L93) and [findActiveMember](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketRepository.java#L27-L37) together. The account and campus membership must be active. Creation requires a student membership there. During a write, a shared lock on that membership keeps a concurrent deactivation from changing it between the check and the write.

The UUID identifies the row. The shorter `CD-` reference helps people recognise the ticket. [insertOpen](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketRepository.java#L39-L53) trims the text, sets `OPEN` and saves the requester from the membership. [Ticket.java](../../backend/src/main/java/in/campus/desk/backend/module/ticket/Ticket.java) describes the table constraints. The repository runs the SQL through Spring’s `JdbcClient`.

## 3. Open the saved ticket and find it on the admin board

[Source · `frontend/src/components/ticket-state.ts` · lines 7–10](../../frontend/src/components/ticket-state.ts#L7-L10)

```ts
export type TicketDialog =
  | { kind: "closed" }
  | { kind: "create" }
  | { kind: "detail"; id: string };
```

These are **screen states**. Only `detail` carries an ID. The [detail query](../../frontend/src/components/tickets.tsx#L120-L129) uses `skipToken` in the other two states, so opening a blank form cannot fetch a ticket. The **database status** stays `OPEN` when you close the dialog.

Start with **My tickets** and **Resolved** selected. The [created action](../../frontend/src/components/ticket-state.ts#L23-L47) keeps My tickets, clears the status filter and opens the returned ID. Otherwise the new open ticket would be hidden by the filter.

The admin can open the same ticket from the campus feed. [The list service](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java#L57-L70) reserves `MINE` for students. It asks for one extra row to decide whether to return a cursor. [The feed query](../../frontend/src/components/tickets.tsx#L106-L119) uses that cursor to load the next page.

**Optional vote exercise** — Send `upvoted: true` twice. The [vote handler](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java#L72-L76) sets the same desired state each time. The [preview](../../frontend/src/components/ticket-state.ts#L51-L62) shows a pending vote immediately and disappears if the request fails. Votes refresh the voter’s queries directly. Other viewers see the change on their next read.

## 4. Resolve exactly one open ticket

[The dialog](../../frontend/src/components/tickets.tsx#L344-L365) shows the resolution form to an admin viewing an open ticket. Compare the form with step 1. Which value goes in the URL?

[Source · `frontend/src/components/resolve-ticket-form.tsx` · lines 18–28](../../frontend/src/components/resolve-ticket-form.tsx#L18-L28)

```tsx
  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;

    const fields = new FormData(event.currentTarget);
    // The ID belongs in the URL. Only the summary goes in the JSON body.
    onResolve({
      ticketId,
      data: { summary: String(fields.get("summary") ?? "") },
    });
  }
```

The [resolve mutation](../../frontend/src/components/tickets.tsx#L145-L152) passes the ID and body separately to [resolveTicket](../../frontend/src/api/generated/platform.ts#L437). The [controller](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketController.java#L76-L82) validates the summary. The service checks the Campus Admin role even if someone sends a request outside the UI.

[Source · `backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java` · lines 40–49](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketService.java#L40-L49)

```java
    public TicketDetail resolve(String email, String campus, UUID id, String summary) {
        var admin = requireWriter(email, campus, CAMPUS_ADMIN);
        if (!tickets.resolveIfOpen(admin, id, summary)) {
            // A missing or out-of-campus ticket is a 404. An existing closed ticket is a 409.
            requireTicket(admin, id);
            throw new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT, "This ticket was already resolved.");
        }
        events.publishEvent(new TicketEvents.Changed(admin.campus()));
        return tickets.detail(admin, id).orElseThrow(TicketService::missing);
    }
```

Now read the database operation behind `resolveIfOpen`. Two admins could both have seen `OPEN` a second ago. PostgreSQL checks the status as part of the update itself.

[Source · `backend/src/main/java/in/campus/desk/backend/module/ticket/TicketRepository.java` · lines 55–69](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketRepository.java#L55-L69)

```java
    boolean resolveIfOpen(Viewer admin, UUID id, String summary) {
        // Checking OPEN in the UPDATE lets only one concurrent resolution win.
        int updated = db.sql("""
                update tickets
                set status = 'RESOLVED', resolution_summary = :summary, resolved_by_member_id = :admin,
                    resolved_at = now(), updated_at = now()
                where campus_id = :campus and id = :id and status = 'OPEN'
                """)
                .param("summary", summary.strip())
                .param("admin", admin.member())
                .param("campus", admin.campus())
                .param("id", id)
                .update();
        return updated == 1;
    }
```

| Result | What the user sees |
| --- | --- |
| One row changed | The saved summary, resolver and timestamp appear after refresh. |
| Zero rows changed, ticket exists on this campus | 409. The board explains that another admin resolved it and fetches the winning summary. |
| Zero rows changed, no matching ticket on this campus | 404. A ticket from another campus cannot be updated here. |
| Signed-in user lacks the required membership or role | 403. The service stops before the update. |

## 5. Get the saved answer back to the student

The service publishes `Changed` inside its transaction. [TicketEvents.afterCommit](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketEvents.java#L32-L37) waits for the transaction to commit before sending `refresh` to campus subscribers. A rolled-back write sends no success signal.

[Source · `frontend/src/components/use-ticket-events.ts` · lines 8–20](../../frontend/src/components/use-ticket-events.ts#L8-L20)

```ts
  const refresh = useCallback(
    () => client.invalidateQueries({ queryKey: ["tickets", campus] }),
    [client, campus],
  );

  useEffect(() => {
    if (typeof EventSource === "undefined") return;
    const stream = new EventSource(`${getListTicketsUrl(campus)}/events`);
    // Also catch changes between the initial read and subscription or reconnect.
    stream.onopen = refresh;
    stream.onmessage = refresh;
    return () => stream.close();
  }, [campus, refresh]);
```

The browser keeps a server-sent events connection open on `/events`. A message tells React Query to mark keys starting with `["tickets", campus]` stale. Active queries fetch again, so each viewer gets their own authorised data. [getTicket](../../frontend/src/api/generated/platform.ts#L1645) returns the summary that the [resolution panel](../../frontend/src/components/tickets.tsx#L344-L355) renders.

The writer also refreshes on mutation success. Opening or reconnecting the stream triggers another refresh. If a message is missed, the active feed polls every 30 seconds and open details poll every five seconds. After the detail returns `RESOLVED`, its five-second timer stops.

## Try it with two browser profiles

1. Use local student and Campus Admin accounts on the same campus in separate browser profiles. Open Network in both and filter by `tickets`.
2. As the student, submit **Projector** with a description. Keep its detail open. Compare the POST response ID with the admin’s detail URL.
3. As the admin, resolve it with **Replaced cable**. In the student profile, find the `refresh` message and the GET response containing `resolution.summary`.
4. Predict what happens if another admin submits a different summary for that ID. Check the [integration test](../../backend/src/test/java/in/campus/desk/backend/module/campus/TicketControllerTest.java#L59-L84) to see the second POST and the student’s final GET.

<details>
<summary>Trainer notes and checks</summary>

In session 3, trace the form and the HTTP requests. In session 7, draw the three dialog states and the two ticket statuses separately. In session 8, ask students to identify the SQL condition that protects the first answer.

The second POST gets 409. The student still sees **Replaced cable** in the detail and can find the same ID under My tickets with Resolved selected. A refresh can remove the form before a second admin clicks. Use the automated test for a repeatable demonstration.

From `frontend`, run `bun test tests/ticket-state.test.ts` for the [dialog and vote tests](../../frontend/tests/ticket-state.test.ts). From `backend` with Docker running, run `./mvnw -Dtest=TicketControllerTest test` for the HTTP and database checks.

</details>

[Previous · Student access](student-access.md)
