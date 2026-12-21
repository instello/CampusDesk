# CampusDesk frontend course

Twelve chapters fit into eight teaching sessions. Open a chapter directly to project it in class or study it independently. Examples come from the CampusDesk frontend and its isolated [ticket lab](../../../training/ticket-lab/README.md). Follow the source link beside a block to read its surrounding code. Fragments may start inside a function or JSX element.

## Study the requirements

Open the [feature specifications](../../../docs/specifications/README.md) before each session. Pick one acceptance criterion, predict the result, then compare it with the linked code and test.

| Sessions | Read before class |
| --- | --- |
| 1–2 | [Shared sign-in](../../../docs/specifications/01-authentication.md) and [campus setup](../../../docs/specifications/02-campus-setup.md) |
| 3–4 | [Ticket updates](../../../docs/specifications/05-tickets.md) and [API errors](../../../docs/specifications/06-api-errors.md) |
| 5–6 | [Student access](../../../docs/specifications/04-student-access.md) and [session routing](../../../docs/specifications/01-authentication.md) |
| 7–8 | [Field validation](../../../docs/specifications/06-api-errors.md) and the [ticket resolution exercise](../../../docs/specifications/README.md#classroom-exercise) |

## Follow a feature across screens

Use the [project flows](../../../docs/flows/README.md) alongside the session plan for live demonstrations.

| Walkthrough | Question for the class |
| --- | --- |
| [Authentication](../../../docs/flows/authentication.md) | Why can the same code verification lead to different screens? |
| [Campus review](../../../docs/flows/campus-review.md) | Why does a reply return to review instead of approving the campus? |
| [Student access](../../../docs/flows/student-access.md) | Why does a successful change sometimes move the list to another page? |
| [Ticket creation and resolution](../../../docs/flows/tickets.md) | How does the student see the resolution, and what if two admins submit at once? |

## Session plan

| Session | Chapters in teaching order | Demonstration |
| --- | --- | --- |
| 1 | Beginner 1 [Introduction to React](beginner-01-react.md) · Beginner 2 [Create and use components](beginner-02-components.md) | Locate the home header and trace props into a button |
| 2 | Beginner 3 [Styling with Tailwind CSS](beginner-03-tailwind.md) · Beginner 4 [Routing and navigation](beginner-04-routing.md) | Resize the page and follow a sign-in link |
| 3 | Beginner 5 [React hooks](beginner-05-hooks.md) | Trace a state change and subscription cleanup |
| 4 | Beginner 6 [API calls, promises and Orval](beginner-06-api.md) | Sections 6.1–6.2 · Follow a POST from the form to Spring |
| 5 | Beginner 7 [Introduction to TypeScript](beginner-07-typescript.md) · Beginner 6 [API calls, promises and Orval](beginner-06-api.md) | Teach types first, then sections 6.3–6.4 on queries and code generation |
| 6 | Pro 1 [Next.js App Router](pro-01-nextjs.md) | Draw the server and client parts of a campus visit |
| 7 | Pro 2 [Advanced TypeScript for React](pro-02-typescript.md) · Pro 3 [Advanced React hooks](pro-03-hooks.md) | Check an API error and trace a reusable hook |
| 8 | Pro 4 [Advanced React Query](pro-04-query.md) · Pro 5 [Forms, components and delivery](pro-05-tools.md) | Trace a vote, review release checks and demonstrate learning |

## Trainer deadlines

Plan for **eight 90-minute sessions**. Times below are minutes from the start of class. Each row gives the deadline for finishing that block. Use the linked chapters above for examples and exercises. If the timetable changes, scale the blocks proportionally and keep the end-of-session check.

**Course milestones** — Finish React fundamentals by session 3, complete the beginner syllabus by session 5 and assess the full student journey in session 8.

### Session 1 · React and components

| Finish by | Cover in class |
| --- | --- |
| 15 min | **1.1–1.3** Start CampusDesk. Compare Vite and App.jsx with the Next.js entry point. |
| 35 min | **1.4–1.5** Read JSX and locate the home page, components and public assets. |
| 60 min | **2.1–2.3** Trace function components, props and callbacks through SubmitButton and EmailForm. |
| 80 min | **2.4–2.5** Follow imports and exports. Have pairs draw the component tree and edit one link label. |

- [ ] **By minute 90** — Each pair identifies the parent, child and prop that controls the button label.

### Session 2 · Styling and navigation

| Finish by | Cover in class |
| --- | --- |
| 20 min | **3.1–3.2** Locate Tailwind dependencies, global CSS and light and dark theme values. |
| 40 min | **3.3–3.5** Resize the sign-in card and student list. Compare utilities, breakpoints, flex and grid. |
| 60 min | **4.1–4.3** Map React Router concepts to CampusDesk pages, links and header navigation. |
| 80 min | **4.4–4.5** Trace a return path, inspect nested layouts and run the routing tests. |

- [ ] **By minute 90** — Each pair shows one responsive change and predicts the destination for two memberships with and without a valid return path.

### Session 3 · React hooks

| Finish by | Cover in class |
| --- | --- |
| 20 min | **5.1** Trace the email and code screens with useState. |
| 40 min | **5.2** Follow the ticket event subscription from setup to cleanup. |
| 60 min | **5.3–5.4** Demonstrate OTP focus with useRef and inspect how OTP slots read context. |
| 80 min | **5.5** Inspect useTheme, then run the Change email exercise in pairs. |

- [ ] **By minute 90** — Each pair explains why the address remains, the digits disappear and an old ticket stream must close.

### Session 4 · Promises and Fetch

| Finish by | Cover in class |
| --- | --- |
| 20 min | **6.1.1–6.1.4** Predict promise states, then, catch and finally. Discuss wrapping a one-time callback. |
| 40 min | **6.1.5–6.1.9** Trace async, await and try/catch. Compare sequential work with Promise.all and diagnose missing returns. |
| 60 min | **6.2.1–6.2.4** Follow HTTP methods, CSRF, JSON parsing and HTTP errors through the request helper. |
| 80 min | **6.2.5–6.2.6** Run the lab loading, success and failure examples. Inspect the two network requests and run the request tests. |

- [ ] **By minute 90** — Each pair explains why the CSRF GET precedes the POST and what happens if the token is missing. Resume chapter 6 at section 6.3 next session.

### Session 5 · TypeScript and generated API clients

| Finish by | Cover in class |
| --- | --- |
| 20 min | **7.1–7.4** Read primitive types, arrays, objects, function signatures, interfaces and aliases. |
| 35 min | **7.5–7.7** Trace typed props, state and inference. Run the leading-zero OTP test. |
| 60 min | **6.3.1–6.3.5** Compare Fetch with queries and mutations. Identify the cache key and invalidation after ticket creation. |
| 80 min | **6.4.1–6.4.4** Follow Orval configuration, custom mutators and generated browser and server clients. |

- [ ] **By minute 90** — Each pair locates the generated POST, handwritten request helper and UI loading state, then explains which file to change for each concern.

### Session 6 · Next.js

| Finish by | Cover in class |
| --- | --- |
| 20 min | **1.1–1.4** Draw the App Router tree and identify layouts, pages and the client boundary. |
| 35 min | **1.5–1.6** Reset the lab using a Server Action. Compare its Route Handler with Spring rewrites. |
| 50 min | **1.7–1.9** Inspect Suspense, loading UI and metadata. Discuss where an error boundary belongs. |
| 75 min | **1.10–1.12** Trace server fetching, React Query, session checks and the middleware or Proxy concept. |
| 85 min | **1.13** Plan a Vercel preview with a reachable backend. |

- [ ] **By minute 90** — Each pair labels the browser, Next.js and Spring steps on a signed-out campus visit.

### Session 7 · Advanced types and hooks

| Finish by | Cover in class |
| --- | --- |
| 25 min | **2.1–2.5** Read generics, utility types, type guards, unions and nested responses. |
| 45 min | **2.6–2.8** Trace typed query results, design a hook signature and inspect button composition. |
| 65 min | **3.1–3.2** Compare useCallback and useMemo using the refresh function and FieldError. |
| 80 min | **3.3–3.4** Trace the ticket reducer and the useTicketEvents subscription. |

- [ ] **By minute 90** — Each pair identifies a malformed API value and explains how the ticket hook cleans up when the campus changes.

### Session 8 · Advanced queries and final demonstration

| Finish by | Cover in class |
| --- | --- |
| 20 min | **4.1–4.3** Compare cache lifetimes, cursor pagination, infinite queries and error boundaries. |
| 40 min | **4.4–4.7** Trace a vote, test rollback and distinguish parallel queries, dependent queries and invalidation. |
| 55 min | **5.1–5.2** Compare Zustand, React Hook Form, TanStack Form and Zod using the email screen. |
| 65 min | **5.3–5.5** Discuss code splitting, CI/CD checks and the shared shadcn button. |
| 85 min | Run the [final demonstration](#final-demonstration) in parallel pairs. Swap presenters after 10 minutes. |

- [ ] **By minute 90** — Record a result for all five assessment tasks and identify any item that needs a retry.

## Prepare for class

- **Students** — Start with the [local setup](../../README.md#run-locally). Run frontend commands from the frontend directory. The source links and tests also work for a reading session without a running Spring service once dependencies are installed.
- **Trainers** — Prepare a local test account with campus access, Mailpit, sample tickets and a campus admin account for the student list. Use fictional data. Keep real codes, cookies and tokens off the projector.
- **For self-study** — Predict the result before following a source link. Try the exercise, then expand the trainer notes. Record one prediction that changed and the exact source line that explained it.
- **Lab preparation** — Start both [lab servers](../../../training/ticket-lab/README.md) before sessions 1, 2, 4, 6 and 8. Vite, React Router, React Hook Form and Zustand run only in the lab. Use the practice board for DELETE. Production sign-in and campus records remain in CampusDesk.

## Final demonstration

Ask each pair to follow a student from the home page to a campus ticket. Mark each task as independent, with help or retry.

1. Locate the sign-in link, name its props and show how the header changes with viewport width.
2. Explain why the address survives Change email and the digits disappear.
3. Predict the CSRF and verification requests. Explain how an invalid code becomes a visible error.
4. Distinguish the server session check from the browser's ticket query.
5. Trace the keys refreshed after a vote. Explain which other campus should be unaffected.

For a retry, change one input such as the requested destination or selected ticket and ask for a new prediction.
