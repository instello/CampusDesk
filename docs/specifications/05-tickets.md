[Feature specifications](README.md) · [GitHub issue #5](https://github.com/instello/CampusDesk/issues/5) · Closed as completed

# Campus ticket submission, tracking, and resolution

## Study guide · Sessions 3, 7 and 8

[Follow a ticket through the frontend and backend](../../frontend/docs/course/flow-tickets.md) and try the two-admin exercise.

The [event subscription](../../frontend/src/components/use-ticket-events.ts) listens on `GET /api/campuses/{campus}/tickets/events`. A notification triggers a fresh read. The separate classroom lab uses fictional tickets and different routes.

**Predict the outcome** — Two students open the same ticket. One upvotes it twice by submitting the same desired state. What should both see?

<details>
<summary>Check your reasoning</summary>

The total increases by one. Only the voter sees their own upvote selected. A student cannot resolve the ticket.

</details>

### Trace the requirement in CampusDesk

- [Frontend · tickets.tsx](../../frontend/src/components/tickets.tsx)
- [Backend · TicketController.java](../../backend/src/main/java/in/campus/desk/backend/module/ticket/TicketController.java)
- [Test · anotherStudentsFeedAndVotesAreIndependent](../../backend/src/test/java/in/campus/desk/backend/module/campus/TicketControllerTest.java)

From `backend/` with Docker running, try this focused test.

```sh
./mvnw -Dtest=TicketControllerTest#anotherStudentsFeedAndVotesAreIndependent test
```

## Problem and outcome

Students can report campus issues, track the outcome, and upvote tickets. Campus Admins review and resolve tickets.

## Scope

- **In scope** — Campus ticket submission, tracking, upvotes, and Campus Admin resolution.

## Functional requirements

### Submit and track a ticket

- **User story** — As a student, I want to report an issue and follow its outcome.
- **Flow and rules** — Submit a subject and description. The ticket starts Open. Active students and Campus Admins can browse tickets in their own campus. Students can filter to tickets they raised.

### Add or remove an upvote

- **User story** — As a student, I want to upvote a ticket so the Campus Admin knows it affects me.
- **Flow and rules** — Each student can add or remove one upvote per ticket. Display the total and the current student’s vote state.

### Resolve a ticket

- **User story** — As a Campus Admin, I want to record how a ticket was resolved.
- **Flow and rules** — Enter a resolution summary for an Open ticket. CampusDesk marks it Resolved and records the Campus Admin and resolution time. Students can see the outcome in the ticket detail.

## Frontend requirements

- Provide a cursor-based ticket feed, an own-ticket filter, a submission form, and a ticket detail view.
- Show the upvote count and state, ticket status, and resolution summary. Show the resolve control to Campus Admins for Open tickets.

## Backend requirements

- Use the shared `session` cookie from [#1](01-authentication.md). Resolve the account’s active membership for the path campus on every request. A platform grant or a role in another campus grants no ticket permissions here. Students can submit tickets and set their upvotes. Campus Admins can resolve tickets.
- Include `upvoteCount` and `upvotedByCurrentUser` in ticket list and detail responses. Return false for users who cannot vote. Enforce one upvote per student and ticket. Repeating the PUT is safe.
- Sort the ticket feed by `(createdAt, id)` descending. Bind the opaque cursor to the viewer, campus, and filters. Return `items` and `nextCursor`, using null at the end.
- Persist the resolution summary, Campus Admin identity, and resolution time in the same transaction as the status change from Open to Resolved. Reject repeat resolution attempts with `409 Conflict`.

### Database entities

- **`Ticket` (`tickets`)** — Store a UUID primary key, `campus_id`, `requester_member_id`, a campus-scoped `reference`, `subject`, `description`, `status`, `created_at`, and `updated_at`. Each Campus has many tickets. Each ticket belongs to one Campus and one requesting `CampusMember`. Generate the reference server-side and enforce uniqueness on `(campus_id, reference)`.
- **Ticket resolution fields** — Store nullable `resolution_summary`, `resolved_by_member_id`, and `resolved_at` on the ticket. A check constraint allows only `OPEN` and `RESOLVED`. All three resolution fields must be absent for an open ticket and present for a resolved ticket. Subject, description, and any resolution summary must be nonblank.
- **`TicketUpvote` (`ticket_upvotes`)** — Store `ticket_id`, `voter_member_id`, `campus_id`, and `created_at`. Use `(ticket_id, voter_member_id)` as the composite primary key. A ticket and a campus member can each have many upvote rows. One row represents an active upvote. Removing an upvote deletes the row.
- **Existing relationships** — Reuse `Campus` and `CampusMember`. The ticket requester, resolver, and voter reference campus memberships, which already link the account and its campus.

### Integrity and query constraints

- Enforce same-campus references with composite foreign keys. A ticket’s `(campus_id, requester_member_id)` and `(campus_id, resolved_by_member_id)` reference `CampusMember(campus_id, id)`. An upvote’s `(campus_id, ticket_id)` references `Ticket(campus_id, id)` and its `(campus_id, voter_member_id)` references `CampusMember(campus_id, id)`. Add the corresponding composite unique constraints on the referenced tables.
- Check role and active membership on each write. Students can submit and upvote. Campus Admins can resolve. Resolve with an atomic update conditioned on `OPEN` so a concurrent second resolution returns `409` and preserves the first result.
- Insert an upvote with conflict-safe handling and delete by its composite key. Derive `upvoteCount` and `upvotedByCurrentUser` from the upvote rows when reading or returning the result of a vote mutation.
- Index the ticket feed by `(campus_id, created_at DESC, id DESC)`. Support status and own-ticket queries with indexes that include `status` or `requester_member_id` before the cursor columns. The upvote primary key supports lookup by ticket and by ticket plus voter.

## Endpoints

API errors follow the shared RFC 9457 contract in [#6](06-api-errors.md).

1. **Submit a ticket** — `POST /api/campuses/{campus}/tickets`

   Create a new campus ticket for the signed-in student.

   - **Inputs** — Path: `campus` (ID or slug). Shared `session` cookie with active Student membership in this campus. JSON body: required `subject` and `description` (nonblank strings).

     ```json
     {
       "subject": "Library portal access",
       "description": "My account cannot open the library portal."
     }
     ```

   - **Success responses**
     - `201 Created` — Ticket created.

       ```json
       {
         "id": "tkt_1",
         "reference": "CD-104",
         "subject": "Library portal access",
         "status": "OPEN",
         "updatedAt": "2026-12-11T09:00:00Z",
         "upvoteCount": 0,
         "upvotedByCurrentUser": false
       }
       ```

   - **Error responses**
     - `400` Bad Request — Invalid request body, filter, or pagination. Field violations use `VALIDATION_ERROR`.
     - `401` Unauthorized — Missing or invalid shared session.
     - `403` Forbidden — Active membership with the required role or requester permission is required.
     - `404` Not Found — Campus or requested resource is unavailable.

2. **List campus tickets** — `GET /api/campuses/{campus}/tickets`

   Return a cursor-paginated ticket feed with the selected filters and engagement counts.

   - **Inputs** — Path: `campus` (ID or slug). Shared `session` cookie with active Student or Campus Admin membership in this campus. Optional query: `status` (`OPEN` or `RESOLVED`), `view` (`ALL` or `MINE` for students, default `ALL`), `cursor` (omit for the first batch), and `limit` (integer 1–100, default 20).

   - **Success responses**
     - `200 OK` — Campus ticket list.

       ```json
       {
         "items": [
           {
             "id": "tkt_1",
             "reference": "CD-104",
             "subject": "Library portal access",
             "status": "OPEN",
             "updatedAt": "2026-12-11T09:00:00Z",
             "upvoteCount": 4,
             "upvotedByCurrentUser": true
           }
         ],
         "nextCursor": "eyJjdXJzb3IiOiJleGFtcGxlIn0"
       }
       ```

   - **Error responses**
     - `400` Bad Request — Invalid request body, filter, or pagination. Field violations use `VALIDATION_ERROR`.
     - `401` Unauthorized — Missing or invalid shared session.
     - `403` Forbidden — Active membership with the required role or requester permission is required.
     - `404` Not Found — Campus or requested resource is unavailable.

3. **Get ticket details** — `GET /api/campuses/{campus}/tickets/{ticket}`

   Return the ticket’s status, engagement counts, and recorded resolution.

   - **Inputs** — Path: `campus` (ID or slug), `ticket` (ID). Shared `session` cookie with active Student or Campus Admin membership in this campus. No request body or query.

   - **Success responses**
     - `200 OK` — Ticket details and recorded resolution.

       ```json
       {
         "id": "tkt_1",
         "reference": "CD-104",
         "subject": "Library portal access",
         "status": "RESOLVED",
         "updatedAt": "2026-12-11T09:00:00Z",
         "upvoteCount": 4,
         "upvotedByCurrentUser": true,
         "description": "My account cannot open the library portal.",
         "resolution": {
           "summary": "Library portal access was restored.",
           "resolvedBy": {
             "name": "Sam Lee",
             "role": "CAMPUS_ADMIN"
           },
           "resolvedAt": "2026-12-11T09:20:00Z"
         }
       }
       ```

   - **Error responses**
     - `401` Unauthorized — Missing or invalid shared session.
     - `403` Forbidden — Active membership with the required role or requester permission is required.
     - `404` Not Found — Campus or requested resource is unavailable.

4. **Set my ticket upvote** — `PUT /api/campuses/{campus}/tickets/{ticket}/upvote`

   Add or remove the student’s upvote and return the updated total and vote state.

   - **Inputs** — Path: `campus` (ID or slug), `ticket` (ID). Shared `session` cookie with active Student membership in this campus. JSON body: required `upvoted` (boolean). Use `true` to add or `false` to remove.

     ```json
     {
       "upvoted": false
     }
     ```

   - **Success responses**
     - `200 OK` — Updated vote state.

       ```json
       {
         "upvoteCount": 3,
         "upvotedByCurrentUser": false
       }
       ```

   - **Error responses**
     - `400` Bad Request — Invalid request body, filter, or pagination. Field violations use `VALIDATION_ERROR`.
     - `401` Unauthorized — Missing or invalid shared session.
     - `403` Forbidden — Active membership with the required role or requester permission is required.
     - `404` Not Found — Campus or requested resource is unavailable.

5. **Resolve a ticket** — `POST /api/campuses/{campus}/tickets/{ticket}/resolve`

   Record the Campus Admin’s fix and mark the ticket Resolved.

   - **Inputs** — Path: `campus` (ID or slug), `ticket` (ID). Shared `session` cookie with active Campus Admin membership in this campus. JSON body: required `summary` (nonblank string). Available on Open tickets.

     ```json
     {
       "summary": "Library portal access was restored."
     }
     ```

   - **Success responses**
     - `200 OK` — Records the fix and marks the ticket Resolved.

       ```json
       {
         "id": "tkt_1",
         "status": "RESOLVED",
         "resolution": {
           "summary": "Library portal access was restored.",
           "resolvedBy": {
             "name": "Sam Lee",
             "role": "CAMPUS_ADMIN"
           },
           "resolvedAt": "2026-12-11T09:20:00Z"
         }
       }
       ```

   - **Error responses**
     - `400` Bad Request — Invalid request body, filter, or pagination. Field violations use `VALIDATION_ERROR`.
     - `401` Unauthorized — Missing or invalid shared session.
     - `403` Forbidden — Active membership with the required role or requester permission is required.
     - `404` Not Found — Campus or requested resource is unavailable.
     - `409` Conflict — The ticket is no longer in a state that allows this action.

## Acceptance criteria

- [ ] Students can submit and track campus tickets. Cross-campus access is denied.
- [ ] One endpoint adds or removes a student’s upvote. Ticket lists and details return the count and current user’s vote state.
- [ ] Only a Campus Admin can resolve a ticket with a summary. The student sees the resolution immediately.

- [ ] The database rejects duplicate upvotes, cross-campus associations, and inconsistent resolution fields. Concurrent resolution preserves the first Campus Admin’s summary and attribution.

## Dependencies and open questions

- Campus Admin membership comes from [#2](02-campus-setup.md). Direct student creation and sign-in are defined in [#4](04-student-access.md). API errors follow [#6](06-api-errors.md).

[Return to the study plan](README.md)
