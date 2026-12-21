[Feature specifications](README.md) · [GitHub issue #4](https://github.com/instello/CampusDesk/issues/4) · Closed as completed

# Direct student creation and workspace sign-in

## Study guide · Sessions 4, 5 and 7

Creating a student grants immediate membership. Use the same email code flow for the first and later visits.

**Predict the outcome** — The same student belongs to East and West. What happens when East deactivates the student?

<details>
<summary>Check your reasoning</summary>

The next East request must be denied even with an existing session. West access remains active.

</details>

### Trace the requirement in CampusDesk

[Follow the step-by-step walkthrough](../../frontend/docs/course/flow-student-access.md)

- [Frontend · students.tsx](../../frontend/src/components/students.tsx)
- [Backend · StudentController.java](../../backend/src/main/java/in/campus/desk/backend/module/campus/StudentController.java)
- [Test · immediateSignInAndCampusScopedDeactivation](../../backend/src/test/java/in/campus/desk/backend/module/campus/StudentControllerTest.java)

From `backend/` with Docker running, try this focused test.

```sh
./mvnw -Dtest=StudentControllerTest#immediateSignInAndCampusScopedDeactivation test
```

## Problem and outcome

- A Campus Admin adds a student by entering their USN, full name, and email address.
- The student can immediately sign in to the campus workspace with the code sent to that email. First-time and returning students follow the same steps.

## Scope

- **In scope** — Create, list, and deactivate students within a campus. Reuse workspace sign-in and sign-out.
- **Out of scope** — Roster imports, activation emails, separate student activation, self-registration, campus SSO, and ticket workflows.

## Functional requirements

### Add a student

- As a Campus Admin, I can open **Students**, select **Add student**, and enter the student’s USN, full name, and email.
- Require all three fields. Trim whitespace and validate the email address.
- On save, create the student profile and an active Student membership in the selected campus. Show the student as **Active** in the list.
- If the USN or email is already in use in this campus, explain the conflict and preserve the existing record and role.

### Sign in and sign out

- As a student, I can open the campus workspace sign-in page, enter the email my Campus Admin used, and verify the six-digit code.
- Open the selected campus after verification if I have active access. If I already have a valid session, use it to check access.
- Never ask for a USN during sign-in. Signing in alone cannot create or reactivate a membership.
- Use the existing workspace sign-out flow to end the session.

### Deactivate a student

- As a Campus Admin, I can deactivate a student from the student list.
- Keep the student record and show it as **Inactive**. Block access to this campus immediately, including from existing sessions. Preserve access to other campuses.

## Frontend requirements

- Show Campus Admins a student list with USN, full name, email, status, and a deactivation action for active students.
- Provide an **Add student** form with field-level errors and clear conflict messages. Refresh the list after creation or deactivation.
- Reuse the workspace sign-in page and generic code-request confirmation. Direct students who lack access to their Campus Admin.

## Backend requirements

- Require an active Campus Admin membership in the target campus for student management. Resolve every student within that campus.
- Create or reuse the account by normalized email, create the active Student membership, and save the profile in one transaction. Roll back all changes if any step fails.
- Admin entry of an email does not verify ownership. Preserve existing verification and account status. Use the standard email-code flow to verify ownership.
- Check active membership on every protected campus request. Exclude inactive memberships from workspace selection.

### Database entities and constraints

- **Account** — Reuse the shared account for a normalized email across campuses.
- **CampusMember** — Reuse the existing `STUDENT` role, `active` flag, and unique `(campus_id, account_id)` constraint. Deactivation sets `active` to false.
- **Student** — Store a UUID, campus, required unique membership link, full name, USN, normalized USN, and timestamps. Read email from the linked account and status from the membership.
- Enforce a unique normalized USN per campus and a same-campus membership link at the database level. Require the linked member to have the Student role.
- Reject duplicate creation even for inactive students. Concurrent requests must preserve uniqueness. The same USN or email can be used in a different campus.

## Endpoints

All student management endpoints require a workspace session and active Campus Admin access. `{campus}` accepts an ID or slug. Return `401` when signed out, `403` for insufficient permissions, and `404` for an unavailable campus or a student outside that campus. Follow [#6](06-api-errors.md) for Problem Details and field errors.

### Create a student

`POST /api/campuses/{campus}/students`

```json
{
  "usn": "1EX26CS001",
  "fullName": "Asha Rao",
  "email": "asha@example.edu"
}
```

- Return `201 Created` with the saved student.

```json
{
  "id": "7a905512-1283-4ce7-94a4-dac0925201e1",
  "usn": "1EX26CS001",
  "fullName": "Asha Rao",
  "email": "asha@example.edu",
  "status": "ACTIVE"
}
```

- Return `400` for invalid fields and `409` for duplicate USNs, duplicate emails, or conflicting campus roles.

### List students

`GET /api/campuses/{campus}/students`

- Accept optional `status` (`ACTIVE` or `INACTIVE`), `page`, and `size`.
- Return `200 OK` with `items` in the student format above, `page`, `size`, and `total`.

### Deactivate a student

`PATCH /api/campuses/{campus}/students/{student}`

- Send `{"active": false}` with the student UUID in the path.
- Return `204 No Content` on success or `400` for invalid input.

### Existing workspace authentication

- Request a code with `POST /api/auth/code` using `email`.
- Verify with `POST /api/auth/verify` using `email` and `code`.
- Read the session with `GET /api/auth/session` and sign out with `POST /api/auth/sign-out`.

## Acceptance criteria

- [ ] A Campus Admin can add one student and immediately see them as active.
- [ ] The student can sign in with their email and code immediately after creation, sign out, and sign back in without any separate setup.
- [ ] An email without an active membership cannot access the campus through sign-in.
- [ ] Invalid input, duplicate identifiers, and conflicting roles leave no partial records or changes to existing access.
- [ ] Concurrent duplicate submissions create at most one student.
- [ ] Adding a student to another campus reuses their account and preserves their other memberships.
- [ ] Students cannot manage students. Campus Admins cannot manage students outside their campus.
- [ ] Deactivation blocks existing and future sessions from accessing that campus while preserving other campus access.

## Dependencies

- Reuse email authentication from [#1](01-authentication.md), campus workspace access from [#2](02-campus-setup.md), and API errors from [#6](06-api-errors.md).

[Return to the study plan](README.md)
