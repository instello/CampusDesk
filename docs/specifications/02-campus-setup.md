[Feature specifications](README.md) · [GitHub issue #2](https://github.com/instello/CampusDesk/issues/2) · Closed as completed

# Campus representative access and workspace setup

## Study guide · Sessions 2 and 6

Compare [the representative’s controller](../../backend/src/main/java/in/campus/desk/backend/module/campus/CampusAccessController.java) with the review controller below. They serve different roles.

**Predict the outcome** — A representative has replied to a clarification request. Can the representative approve it?

<details>
<summary>Check your reasoning</summary>

Only a platform admin can decide. Check how approval grants the representative Campus Admin access without a second sign-in.

</details>

### Trace the requirement in CampusDesk

[Follow the step-by-step walkthrough](../../frontend/docs/course/flow-campus-review.md)

- [Frontend · setup.tsx](../../frontend/src/app/setup/setup.tsx)
- [Backend · CampusReviewController.java](../../backend/src/main/java/in/campus/desk/backend/module/campus/CampusReviewController.java)
- [Test · approvalUsesOnlyTheActiveAdminSessionAndCsrf](../../backend/src/test/java/in/campus/desk/backend/module/platformAuth/CampusReviewTest.java)

From `backend/` with Docker running, try this focused test.

```sh
./mvnw -Dtest=CampusReviewTest#approvalUsesOnlyTheActiveAdminSessionAndCsrf test
```

## Problem and outcome

An authorized campus representative can request a CampusDesk workspace and become its first Campus Admin after platform approval. They use the same verified work email to track the request and sign in to the workspace.

## Scope

- **In scope** — Email verification, campus access requests, manual review, workspace creation, and the first Campus Admin membership.
- **Out of scope** — Student roster onboarding, automatic approval, and granting access to existing workspaces through a setup request.

## Functional requirements

### Verify my work email

- **User story** — As a campus representative, I want to verify my institutional email so I can start a campus setup request.
- **Flow and rules** — Reuse the shared session from [#1](01-authentication.md). If signed out, verify the work email first. An account with no campus memberships can submit and track its own request.

### Submit and track my request

- **User story** — As a campus representative, I want to submit my campus details and check the outcome so I know what is needed to open the workspace.
- **Flow and rules** — Submit full name, job title, campus name, official website, and location. CampusDesk takes the applicant identity and verified email from the session. A new request starts in Pending review. The representative sees only their own requests, including the current clarification question, decline reason, or approved workspace link when applicable. Each normalized verified email can submit one campus setup request total. Once a request exists, send the representative to its status view. An API retry returns that same request regardless of its status or the campus details in a valid retry.

### Review a request and ask for clarification

- **User story** — As a platform admin, I want to verify the representative’s authority and check whether the campus exists so I can make an informed decision.
- **Flow and rules** — Review the application and compare it with existing campuses and open requests. Verify the applicant’s authority through an official campus contact or other evidence accepted by the reviewer. Email verification establishes inbox access. Ask a question to move the request to Needs information and email the requester. The requester’s reply closes that clarification round and returns the request to Pending review. Repeat if needed and preserve the history.

### Approve or decline a request

- **User story** — As a platform admin, I want to record a decision so the representative knows their next step.
- **Flow and rules** — Approval creates the workspace and assigns the first Campus Admin membership in one transaction. Email the workspace link after approval. Decline with a reason and notify the requester. If the campus already exists, direct the requester to its Campus Admin for help with access.

### Open the approved workspace

- **User story** — As the approved representative, I want to open the workspace immediately as its first Campus Admin.
- **Flow and rules**
  1. Approval creates the workspace, grants the existing requester account its first `CAMPUS_ADMIN` membership, and sets the request to Approved in one transaction.
  2. The Approved request page shows **Open workspace**. After the transaction commits, CampusDesk sends the same workspace link to the representative’s verified work email.
  3. Refresh `GET /api/auth/session` after approval. Either link opens the workspace directly for the signed-in requester. If signed out, return to the workspace after shared sign-in. Check membership on the server in both cases.

## Frontend requirements

- **Set up your campus** opens `/setup`. Redirect signed-out representatives to `/sign-in?next=/setup`. Use the universal sign-in form in [#1](01-authentication.md) and resume setup even when the account has other destinations.
- Keep setup and request status available from the account menu. For an existing application show its status instead of another form. Approval offers **Open workspace** using the current session.

- Provide the public setup entry point, email and code steps, request form, and request status page.
- Show pending, needs information, approved, and declined states. Allow the requester to reply only when more information is requested.
- Provide a platform review queue and request detail page with actions to request information, approve, or decline.

## Backend requirements

- Use the shared account and session from [#1](01-authentication.md). Approval makes the membership available on the next authorized request without another code.

- Enforce request ownership and platform reviewer privileges on the server. Verified requesters gain workspace access only after approval.
- Enforce one open request per requester and campus. Persist request status, clarification history, reviewer, and decision time.
- Create the workspace, grant its first membership, and record approval in one transaction. Enforce workspace uniqueness even when requests are approved concurrently. After the transaction succeeds, email the same canonical workspace URL returned by the request API. The URL identifies the workspace and carries no credentials.

### Request lifecycle

- Submit a request to enter `PENDING_REVIEW`. The platform admin can approve, decline, or ask for information only in this state.
- A clarification question moves the request to `NEEDS_INFORMATION`. Only the requester can answer. A valid answer returns the request to `PENDING_REVIEW`.
- `APPROVED` and `DECLINED` are terminal. A state-changing request that loses a race returns `409`. The same verified email cannot submit a new request after either outcome.

### Database entities

- **`Account`** — Reuse the shared identity defined in [#1](01-authentication.md). A verified account can track onboarding before it has any campus membership.
- **`CampusAccessRequest`** — Store ID, requester account FK, immutable normalized verified email snapshot, full name, job title, proposed campus name, official website, location, normalized campus key, status, and timestamps. Store final reviewer FK to `PlatformAdmin`, decision time, decline reason when applicable, and approved campus FK on approval.
- **`CampusAccessClarification`** — One row per clarification round. Store request FK, asking platform admin FK, question, question time, optional reply, and reply time. Constrain each request to one unanswered round and return rounds in order.
- **`Campus`** — Extend the existing entity with a unique slug, official website, location, and unique normalized campus key. Keep its ID, name, and timestamps.
- **`CampusMember`** — Create an active `CAMPUS_ADMIN` membership using the requester’s account and the new campus under the uniqueness rule in [#1](01-authentication.md).
- **`PlatformAdmin`** — Reuse the existing platform identity for clarification and decision attribution.

### Constraints and write sequence

- For the first version, derive the campus key from the canonical website host, normalized campus name, and normalized location. Trim and case-fold names and locations, collapse whitespace, and normalize the host consistently. A shared website host can represent multiple campuses. Reviewers check for near matches before approval.
- Enforce a PostgreSQL unique constraint on the immutable normalized verified email in `CampusAccessRequest`, across all campuses and statuses. On concurrent or repeated submission, return the existing request with `200 OK` and leave its submitted data unchanged. The campus key constraint separately prevents multiple approved workspaces for the same identity across different applicants.
- Lock the request while applying a decision or clarification reply. On approval, insert the campus and initial membership and mark the request approved in one transaction. Roll back all three writes if any fails. If another approval already created the campus, return `409` and leave the request pending so the reviewer can decline it with an explanation.
- Deliver clarification, approval, and decline emails after the state change commits. A delivery failure must never undo a committed decision. The requester can always check the current state from their account.

## Endpoints

All API errors follow the shared RFC 9457 contract in [#6](06-api-errors.md). General errors use the base Problem Details fields. Field validation errors add an `errors` array with `target`, `type`, and `message` on every entry.

### Authentication

- Use the shared code, verification, session and sign-out endpoints in [#1](01-authentication.md) for both representatives and reviewers.
- Require an active platform admin session and a valid CSRF token for every review decision. Do not request a second email code.
- Let reviewers enter and send a question in one step. Confirm approval and decline in a dialog before submitting. Require a nonblank reason for decline.

### Representative requests

1. **Submit a campus access request** — `POST /api/campus-access/requests`

   Create the verified email’s only campus setup request or return the request already associated with that email.

   - **Inputs** — Cookie: `session`. JSON body: required `fullName`, `jobTitle`, `campusName`, `officialWebsite` (URL), and `campusLocation` (all strings).

     Example request body

     ```json
     {
       "fullName": "Sam Lee",
       "jobTitle": "Registrar",
       "campusName": "Example Campus",
       "officialWebsite": "https://example.edu",
       "campusLocation": "Bengaluru"
     }
     ```

   - **Success responses** — `201 Created` for a new request. Examples

     ```json
     {
       "id": "req_1",
       "status": "PENDING_REVIEW"
     }
     ```

     `200 OK` for the existing request in any status, including Approved or Declined. Example:

     ```json
     {
       "id": "req_1",
       "status": "NEEDS_INFORMATION"
     }
     ```
   - **Error responses**
     - `400` — invalid input.
     - `401` — signed out.

2. **List my campus access requests** — `GET /api/campus-access/requests`

   Return the signed-in representative’s request, if one exists. The list contains at most one item. Include `question` while waiting for a reply, `reason` if declined, and `campusId`, `campusSlug`, and `workspaceUrl` if approved. The request page uses `workspaceUrl` for **Open workspace**.

   - **Inputs** — Cookie: `session`. No request body or query parameters.
   - **Success responses** — `200 OK`. Examples

     ```json
     {
       "items": [
         {
           "id": "req_1",
           "campusName": "Example Campus",
           "status": "DECLINED",
           "reason": "Contact your existing Campus Admin."
         }
       ]
     }
     ```
   - **Error responses**
     - `401` — signed out.

3. **Reply to a clarification request** — `POST /api/campus-access/requests/{request}/reply`

   Submit the representative’s answer and return the request to the review queue.

   - **Inputs** — Cookie: `session`. Path: `request` (request identifier). JSON body: required `reply` (string).

     Example request body

     ```json
     {
       "reply": "The principal has authorized me to set up our workspace."
     }
     ```

   - **Success responses** — `200 OK` after returning the request to Pending review. Examples

     ```json
     {
       "id": "req_1",
       "status": "PENDING_REVIEW"
     }
     ```
   - **Error responses**
     - `400` — invalid input.
     - `401` — signed out.
     - `404` — unavailable request.
     - `409` — invalid state.

### Platform review

1. **List campus access requests for review** — `GET /api/platform/campus-access/requests`

   Show platform admins the requests matching the selected status filter.

   - **Inputs** — Cookie: `session`. Query: optional `status` (`PENDING_REVIEW`, `NEEDS_INFORMATION`, `APPROVED`, or `DECLINED`).
   - **Success responses** — `200 OK`. Examples

     ```json
     {
       "items": [
         {
           "id": "req_1",
           "campusName": "Example Campus",
           "status": "PENDING_REVIEW"
         }
       ]
     }
     ```
   - **Error responses**
     - `401` — signed out.
     - `403` — platform access required.

2. **Get a campus access request for review** — `GET /api/platform/campus-access/requests/{request}`

   Show the application details and clarification history to a platform admin.

   - **Inputs** — Cookie: `session`. Path: `request` (request identifier).
   - **Success responses** — `200 OK`. Examples

     ```json
     {
       "id": "req_1",
       "email": "rep@example.edu",
       "fullName": "Sam Lee",
       "jobTitle": "Registrar",
       "campusName": "Example Campus",
       "officialWebsite": "https://example.edu",
       "campusLocation": "Bengaluru",
       "status": "NEEDS_INFORMATION",
       "clarificationHistory": [
         {
           "question": "Can you confirm your authorization?"
         }
       ]
     }
     ```
   - **Error responses**
     - `401` — signed out.
     - `403` — platform access required.
     - `404` — missing request.

3. **Decide a campus access request** — `POST /api/platform/campus-access/requests/{request}/decision`

   Approve the request, decline it, or ask the representative for more information.

   - **Inputs** — Cookie: `session`. Path: `request` (request identifier). JSON body: required `decision` (`APPROVE`, `DECLINE`, or `REQUEST_INFORMATION`). `reason` is required for decline, and `question` is required when requesting information.

     Example request body

     ```json
     {
       "decision": "REQUEST_INFORMATION",
       "question": "Can you confirm your authorization?"
     }
     ```

   - **Success responses** — `200 OK`. Examples

     ```json
     {
       "id": "req_1",
       "status": "APPROVED",
       "campusId": "campus_1",
       "campusSlug": "example-campus",
       "workspaceUrl": "https://campusdesk.example/campuses/example-campus"
     }
     ```

     ```json
     {
       "id": "req_1",
       "status": "DECLINED",
       "reason": "Contact your existing Campus Admin."
     }
     ```

     ```json
     {
       "id": "req_1",
       "status": "NEEDS_INFORMATION",
       "question": "Can you confirm your authorization?"
     }
     ```
   - **Error responses**
     - `400` — invalid input.
     - `401` — signed out.
     - `403` — active platform admin access and a valid CSRF token are required.
     - `404` — missing request.
     - `409` — invalid state or existing campus.

## Acceptance criteria

- [ ] A signed-in platform admin can request information, approve or decline without another OTP. Canceling an approval or decline leaves the request unchanged. A revoked platform grant blocks the next decision.

- [ ] Both new and returning representatives reach setup directly from the public setup action. A signed-in representative skips verification. A pending request with no other destination opens automatically after ordinary sign-in.

- [ ] A representative can verify their email, submit their request, and return later to check its status.
- [ ] A verified email can create one request total. Concurrent or repeated submissions return the same request, including when a different campus is submitted or the existing request is approved or declined.
- [ ] A representative can respond when more information is requested. Other requesters cannot access or respond to that request.
- [ ] Only a platform admin can review or decide an application.
- [ ] Approval creates one workspace and one Campus Admin membership. The status page and approval email link to the same workspace. A signed-in requester enters without another code. A different account gains no access from the link.
- [ ] Approval for an existing workspace creates no duplicate workspace and grants no access. A declined request shows the reviewer's reason.

- [ ] Concurrent approvals for the same campus produce one workspace and one initial membership. The other request stays pending for review.
- [ ] The requester can see the current clarification question or approved workspace link. Clarification history identifies the reviewer and records each question and reply time.

## Dependencies and open questions

- Shared authentication and platform authorization are defined in [#1](01-authentication.md).
- Confirm whether onboarding should capture an official campus identifier and which evidence reviewers will accept as proof of authority.

[Return to the study plan](README.md)
