# CampusDesk feature specifications

A feature specification describes what a user should be able to do and how the system should respond. Start with a user story, predict the result and follow the links into the code. Each guide includes a test you can run and acceptance criteria you can use as a checklist.

[Project flows](../flows/README.md) · [Course schedule](../../frontend/docs/course/README.md) · [Run CampusDesk](../../README.md#getting-started) · [Run backend tests](../../backend/README.md#tests-and-continuous-integration)

## Follow one campus from sign-in to resolution

| Read | Question to answer | Course sessions |
| --- | --- | --- |
| [1 · Shared accounts and sessions](01-authentication.md) | Where does a user go after verifying an email? | 1–3, 6 |
| [2 · Campus setup and review](02-campus-setup.md) | Who can approve a campus and grant its first admin access? | 2, 6 |
| [4 · Student creation and access](04-student-access.md) | What changes when an admin adds or deactivates a student? | 4, 5, 7 |
| [5 · Tickets, upvotes and resolution](05-tickets.md) | Which actions belong to students and which require a Campus Admin? | 3, 7, 8 |
| [6 · API errors](06-api-errors.md) | How does a server error reach the correct form field? | 4, 5, 7 |

The numbers match the original GitHub issues. [3 · Staff invitations](03-staff-invitations-archived.md) was closed as **not planned**. Use it only to discuss how requirements change. Campus Admins add students directly.

## Classroom exercise

A student at East College reports a broken projector. A second student upvotes the ticket. An administrator from West College tries to resolve it.

1. **Identify the actors.** Which campus membership does each person need? Would a platform administrator automatically have the same permissions?
2. **Trace a request.** Find the resolution endpoint in [the ticket requirements](05-tickets.md#endpoints). Identify the campus, ticket and required request body.
3. **Predict the result.** Write one acceptance criterion for the West administrator and one for an East administrator.
4. **Check your reasoning.** Find the controller and test using the guide. Explain what should happen to the ticket after each request.

<details>
<summary>Trainer answer</summary>

- The students need active student access to East. The West administrator's role alone gives no authority in East. A platform grant alone also gives no ticket permissions.
- The West administrator's request must leave the ticket open. A signed-in account without the required East access should receive a forbidden response.
- An active East Campus Admin can submit a resolution summary for the open ticket. The student can then see the resolved status and summary.
- Ask the class to distinguish hiding a button in React from enforcing membership in Spring.

</details>

## Reading the specifications

- **Scope** separates the feature from related work. **Functional requirements** describe the actor, action, rules and alternative outcomes.
- **Frontend and backend requirements** describe what the screen displays and what the server enforces. **Endpoints** show how the two communicate. Example IDs and codes are illustrative.
- **Acceptance criteria** are exercises for the reader. An unchecked box is not a report of a failed test.
- These study copies adapt the linked issue descriptions. Older references to roster activation have been updated in the active guides. Issue status describes the planning record. Check the linked implementation and tests when comparing requirements with current behavior.
- For exact request schemas, run Spring and open [the local OpenAPI document](http://localhost:8080/v3/api-docs). Use the [feature specification template](../../.github/ISSUE_TEMPLATE/feature-specification.md) to draft a new feature.
