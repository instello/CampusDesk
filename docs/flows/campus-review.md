[Project flows](README.md) · [Course guide](../../frontend/docs/course/README.md) · Sessions 2 and 6 · [Campus setup requirements](../specifications/02-campus-setup.md)

# How a campus request moves between two people

A representative submits a request for East College. The reviewer needs to know which department the representative works for. **Why does the setup screen still say Request status after the representative replies?**

## 1. Separate the screen from the decision

The representative uses /setup. The platform admin uses /platform/requests/ followed by the request ID. Each screen reads the same request through a different endpoint.

[Source · `frontend/src/app/setup/setup.tsx` · lines 245–248](../../frontend/src/app/setup/setup.tsx#L245-L248)

```tsx
  // The progress indicator tracks the screen, not the review decision.
  const item = list.data?.items?.[0];
  let currentStep: (typeof steps)[number] = "Verify work email";
  if (list.isSuccess) currentStep = item ? "Request status" : "Campus details";
```

The progress indicator tells the user which screen is open. Once there is a request, all four review states share the Request status screen. The [Tracking component](../../frontend/src/app/setup/setup.tsx) chooses what appears inside it.

| Who acts | Action | Status saved by Spring | Who acts next |
| --- | --- | --- | --- |
| Representative | Submit campus details | `PENDING_REVIEW` | Platform admin |
| Platform admin | Ask a question | `NEEDS_INFORMATION` | Representative |
| Representative | Send a reply | `PENDING_REVIEW` | Platform admin |
| Platform admin | Approve a pending request | `APPROVED` | Representative opens the workspace |
| Platform admin | Decline a pending request | `DECLINED` | Representative reads the reason |

## 2. Follow the question

In [DecisionPanel](../../frontend/src/app/platform/requests/%5Brequest%5D/review.tsx#L69-L93), the reviewer chooses an action. One text area serves two purposes. The function below decides which field belongs in the request.

[Source · `frontend/src/app/platform/review-decision.ts` · lines 7–16](../../frontend/src/app/platform/review-decision.ts#L7-L16)

```ts
export function reviewDecision(
  decision: DecisionRequestDecision,
  text: string,
): DecisionRequest | undefined {
  if (decision === "APPROVE") return { decision };
  const message = text.trim();
  if (!message) return undefined;
  if (decision === "DECLINE") return { decision, reason: message };
  return { decision, question: message };
}
```

For **Request information**, the text becomes a question. For **Decline**, it becomes a reason. Blank text stops either action. Approval sends just the decision. [CampusReviewService](../../backend/src/main/java/in/campus/desk/backend/module/campus/service/CampusReviewService.java#L59-L89) checks the current state before applying it. If another reviewer already acted, the screen reloads the latest details after a conflict.

## 3. Follow the reply back to Spring

[Source · `frontend/src/app/setup/setup.tsx` · lines 292–299](../../frontend/src/app/setup/setup.tsx#L292-L299)

```tsx
  function sendReply(value: string) {
    if (!item?.id) return;
    setMessage("");
    reply.mutate(
      { request: item.id, data: { reply: value } },
      { onSuccess: refresh, onError: (error) => failed(error, "reply") },
    );
  }
```

The reply uses the original request ID. The representative's request body contains a reply, while the reviewer's request contained a question. A successful mutation triggers a fresh read. A validation error asks the user to check the reply.

[Source · `backend/src/main/java/in/campus/desk/backend/module/campus/service/CampusAccessService.java` · lines 107–116](../../backend/src/main/java/in/campus/desk/backend/module/campus/service/CampusAccessService.java#L107-L116)

```java
        if (request.getStatus() != CampusAccessRequest.Status.NEEDS_INFORMATION) {
            throw noOpenClarification();
        }

        var round = clarifications.findByRequestAndReplyIsNull(request)
                .orElseThrow(CampusAccessService::noOpenClarification);
        round.setReply(reply.strip());
        round.setRepliedAt(Instant.now());
        request.setStatus(CampusAccessRequest.Status.PENDING_REVIEW);
        return new CampusAccessRequestResponse(request.getId(), request.getStatus());
```

Read the final two lines. Spring saves the reply against the open round and returns the request to the queue. A reply never approves the campus automatically.

## Try it yourself

Use separate browser profiles for the two users so their session cookies stay separate. Follow [local setup](../../README.md#5-try-the-campus-approval-flow), ask a question before approving and refresh each screen after the other person acts. Predict the status after each step.

From frontend, run `bun test tests/review-decision.test.ts`. Then read [the backend reply tests](../../backend/src/test/java/in/campus/desk/backend/module/campus/CampusAccessReplyTest.java) and find the case for answering only the open round.

<details>
<summary>Trainer check</summary>

Ask students to identify who can answer and who can approve. The request stays on the same screen because it already exists. Its status changes twice during a question and reply. The reviewer must make a separate decision.

</details>

[Previous · Authentication](authentication.md) · [Next · Managing student access](student-access.md)
