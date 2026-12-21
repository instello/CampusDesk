[Feature specifications](README.md) · [GitHub issue #3](https://github.com/instello/CampusDesk/issues/3) · Closed as not planned

# Staff invitations and shared campus sign in

> **Archived proposal.** Staff invitations are outside the current course implementation. The text below describes a proposed flow and includes obsolete roster references. For current access, see [student creation](04-student-access.md) and [shared sign-in](01-authentication.md).

## Problem and outcome

A Campus Admin can invite staff by email. Staff includes teaching and non-teaching employees. Invitees can join the campus, sign in with their verified email, and sign out. Campus Admins and Staff use the shared CampusDesk authentication endpoints. Student sign-in and roster-based activation also use this flow as specified in [#4](04-student-access.md).

## Scope

- **In scope** — staff invitations, account activation, campus membership, shared email-code sign-in, and sign-out.
- **Out of scope** — Student onboarding, staff permissions beyond basic workspace access, and platform admin authentication.

## Functional requirements

### Invite a staff member

- **User story** — As a campus admin, I want to invite an employee by work email so they can join my campus.
- **Flow and rules** — Select the campus in member settings and enter the employee’s email. CampusDesk creates a pending invitation with the Staff role and emails the link. The campus admin can resend or revoke the invitation.

### Accept my invitation

- **User story** — As a staff invitee, I want to verify my invited email and accept so I can access the campus.
- **Flow and rules** — Open the link and confirm acceptance using the invited account. Use [#1](01-authentication.md) to verify the email if signed out. Expired or revoked invitations and mismatched emails cannot grant access.

### Sign in and sign out

- **User story** — As a staff member, I want to use shared email sign-in and end my session when finished so I can control access to my account.
- **Flow and rules** — After ordinary sign-in, follow the destination rules in [#1](01-authentication.md). Signing out revokes the current shared session across CampusDesk.

## Frontend requirements

- Follow [#1](01-authentication.md) for automatic routing and workspace switching. Resume a validated invitation after universal sign-in, then require explicit acceptance by the invited account. Preserve the intended campus and keep the invitation token out of the return URL.
- After acceptance, refresh session access and open the invited campus. Show each campus role independently in the workspace selector.

- Provide an invitation list and form with a work email field. Allow Campus Admins to resend or revoke pending invitations.
- Show campus and role on the invitation page. If the signed-in email differs from the invited email, prompt the user to switch accounts.
- Use the shared sign-in screen for email and code entry, including when resuming an invitation. Show an actionable message for expired or revoked invitations.
- Provide a campus picker for members of multiple campuses and a sign-out control in the workspace.

## Backend requirements

- Use the shared session from [#1](01-authentication.md). An account can sign in before it has any memberships. Only acceptance of a valid invitation grants Staff access.

- Store expiring invitation tokens as hashes. Bind an email code to the email and its verification context. Codes are single-use.
- Enforce the Campus Admin's authority in the target campus and check invitation ownership server-side. Enforce active campus membership on every protected campus API request.
- Keep one account per normalized email and one membership per account and campus. The server sets the role to Staff for every invitation created through this flow.
- Activate the membership and consume the invitation in one transaction. A retry by the same verified recipient returns the membership created by that invitation. An existing membership retains its role.
- Resending rotates the token and expiry. Revoking an invitation invalidates its link and any pending activation through that invitation.

## Endpoints

All API errors follow the shared RFC 9457 contract in [#6](06-api-errors.md). General errors use the base Problem Details fields. Field validation errors add an `errors` array with `target`, `type`, and `message` on every entry.

### Shared authentication

- Use `POST /api/auth/code` with `email` and optional `invitationToken` when resuming an invitation. Bind the challenge to the invitation and email. Verify with `POST /api/auth/verify` as defined in [#1](01-authentication.md).
- A signed-in recipient can proceed directly to acceptance. Verification alone grants no Staff access. Recheck the token and signed-in email on acceptance.
- Refresh `GET /api/auth/session` after acceptance. `POST /api/auth/sign-out` ends the shared session across CampusDesk.

### Invitations

1. **List staff invitations** — `GET /api/campuses/{campus}/invitations`

   Show invitations for the campus administered by the caller.

   - **Inputs** — Cookie: shared `session`. Path: `campus` (ID or slug).
   - **Success responses** — `200 OK`. Examples

     ```json
     {
       "items": [
         {
           "id": "inv_1",
           "email": "staff@example.edu",
           "role": "STAFF",
           "status": "PENDING",
           "expiresAt": "2027-01-10T12:00:00Z"
         }
       ]
     }
     ```
   - **Error responses**
     - `401` — signed out.
     - `403` — campus admin access required.
     - `404` — unavailable campus.

2. **Invite a staff member** — `POST /api/campuses/{campus}/invitations`

   Create a pending Staff invitation and email the invitee an acceptance link.

   - **Inputs** — Cookie: shared `session`. Path: `campus` (ID or slug). JSON body: required `email` (string).

     Example request body

     ```json
     {
       "email": "staff@example.edu"
     }
     ```

   - **Success responses** — `201 Created`. Examples

     ```json
     {
       "id": "inv_1",
       "email": "staff@example.edu",
       "role": "STAFF",
       "status": "PENDING",
       "expiresAt": "2027-01-10T12:00:00Z"
     }
     ```
   - **Error responses**
     - `400` — invalid input.
     - `401` — signed out.
     - `403` — campus admin access required.
     - `404` — unavailable campus.
     - `409` — existing membership or pending invitation.

3. **Resend a staff invitation** — `POST /api/campuses/{campus}/invitations/{invitation}/resend`

   Replace the invitation link and send the invitee a new email.

   - **Inputs** — Cookie: shared `session`. Path: `campus` (ID or slug) and `invitation` (invitation identifier). No request body.
   - **Success responses** — `200 OK` after rotating the link and sending the replacement. Examples

     ```json
     {
       "id": "inv_1",
       "status": "PENDING",
       "expiresAt": "2027-01-12T12:00:00Z"
     }
     ```
   - **Error responses**
     - `401` — signed out.
     - `403` — campus admin access required.
     - `404` — unavailable invitation.
     - `409` — invitation already accepted or revoked.

4. **Revoke a staff invitation** — `DELETE /api/campuses/{campus}/invitations/{invitation}`

   Invalidate the invitation so it can no longer be accepted.

   - **Inputs** — Cookie: shared `session`. Path: `campus` (ID or slug) and `invitation` (invitation identifier). No request body.
   - **Success responses** — `204 No Content`. Empty body after revocation.
   - **Error responses**
     - `401` — signed out.
     - `403` — campus admin access required.
     - `404` — unavailable invitation.
     - `409` — invitation already accepted.

5. **Accept a staff invitation** — `POST /api/invitations/accept`

   Activate the Staff membership after verifying the invited email.

   - **Inputs** — Shared `session` cookie for the verified invitee. JSON body with required `invitationToken` (string).

     Example request body

     ```json
     {
       "invitationToken": "example-token"
     }
     ```

   - **Success responses** — `200 OK`. Examples

     ```json
     {
       "id": "mem_1",
       "campusId": "campus_1",
       "role": "STAFF",
       "status": "ACTIVE"
     }
     ```

     The new membership is available through the existing session.
   - **Error responses**
     - `401` — verification required.
     - `403` — email mismatch.
     - `404` — invalid token.
     - `409` — existing membership.
     - `410` — expired or revoked invitation.

## Acceptance criteria

- [ ] A returning staff member with one destination opens it directly. Multiple destinations, including platform access, are available through the account menu without signing in again.

- [ ] A Campus Admin can invite staff to their campus and resend or revoke their invitations.
- [ ] An invitee with a new email can verify it, accept the invitation, and enter the campus with the assigned role.
- [ ] An existing user can join another campus with the same account and choose between their campuses.
- [ ] A mismatched email, expired link, or revoked link cannot activate membership.
- [ ] Repeated or concurrent acceptance does not duplicate accounts or memberships or change an existing role.
- [ ] A member can return through the shared sign-in page and sign out. The signed-out session can no longer access protected campus APIs.

## Dependencies and open questions

- [#1](01-authentication.md) defines shared sign-in and platform privileges. [#2](02-campus-setup.md) grants the first Campus Admin membership on approval without an additional sign-in.
- Confirm invitation expiry and whether campuses may invite staff using personal email addresses.

[Return to the study plan](README.md)
