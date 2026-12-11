---
name: Feature specification
about: Define a CampusDesk feature with enough detail to build and test it.
type: Feature
---

<!-- Issue title, eg. Allow students to attach files to support tickets -->

## Problem and outcome

<!-- Who needs this feature, what problem does it solve, and what should they be able to do afterward? -->

## Scope

- **In scope**
- **Out of scope**

## Functional requirements

<!-- Repeat the subsection for each user story. Order the stories from entry point to completion. -->

### User story title

- **User story** — As a [role], I want to [action] so I can [outcome].
- **Flow and rules**
  - Describe the entry point, the actor's steps, and what the system does in response.
  - Specify permissions, validation, state changes, and relevant alternate outcomes.

## Frontend requirements

<!-- Specify screens, entry points, controls, and the information each role sees. Cover loading, empty, success, and error states where applicable. Link designs if available. -->

-

## Backend requirements

<!-- Identify any data model changes, constraints, or migration and compatibility needs. Describe side effects such as notifications or audit records when relevant. -->

-

## Endpoints

<!-- Repeat the numbered entry for each endpoint. Omit this section when the feature has no endpoints. -->

API errors follow the [CampusDesk RFC 9457 error contract](https://github.com/jb-portals/CampusDesk/issues/6). General errors use the shared Problem Details fields. Field validation errors include `target`, `type`, and `message` for each violation in `errors`.

<!-- Put example JSON request and response bodies in fenced json blocks, including error examples. -->

1. **`METHOD /api/resource/{resource}`**

   - **Inputs** — List path and query parameters, required headers or cookies, and request body fields. Include types, required or optional status, and constraints.

     Example request body

     ```json
     {
       "name": "Example"
     }
     ```

   - **Success responses**
     - `200 OK` — Describe the outcome and include an example response body or relevant headers. For `204 No Content`, state that the body is empty.

       ```json
       {
         "id": "resource_1",
         "name": "Example"
       }
       ```

   - **Error responses**
     - `400 Bad Request` — Describe which inputs can fail validation. Use the shared error contract and include a formatted example when the response contains endpoint-specific details.

## Acceptance criteria

<!-- Use observable outcomes. Cover the main workflow and relevant edge cases, including invalid input and unauthorized access. -->
<!-- Example structure: Given a precondition, when an actor takes an action, then the system produces a specific result. -->

- [ ]

## Dependencies and open questions

<!-- Link related issues or decisions. Flag questions that would change the scope or expected behavior. -->

-
