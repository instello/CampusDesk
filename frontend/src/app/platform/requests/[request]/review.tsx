"use client";
import {
  ArrowLeft,
  ArrowUpRight,
  Check,
  MessageCircleQuestion,
  X,
} from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { signInUrl } from "@/account-routing";
import type {
  DecisionRequestDecision,
  ReviewDetail,
} from "@/api/generated/models";
import { useDecideReview, useGetReview } from "@/api/generated/platform";
import { ApiError } from "@/api/request";
import { RequestStatus } from "@/components/request-status";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogTitle,
} from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Console, displayDate, ReviewError } from "../../console";

const actions = {
  APPROVE: {
    title: "Approve request",
    detail:
      "This creates a workspace and makes the representative its first Campus Admin. Approval is final.",
    icon: Check,
    variant: "default",
  },
  REQUEST_INFORMATION: {
    title: "Request information",
    detail:
      "The representative will receive your question by email and can reply in campus setup.",
    icon: MessageCircleQuestion,
    variant: "outline",
  },
  DECLINE: {
    title: "Decline request",
    detail:
      "The representative will receive your reason by email. This decision is final.",
    icon: X,
    variant: "destructive",
  },
} as const;
const card = "border rounded-2xl bg-card p-6 shadow-xs space-y-5";
function DecisionPanel({
  item,
  id,
  reload,
}: {
  item: ReviewDetail;
  id: string;
  reload: () => Promise<unknown>;
}) {
  const mutation = useDecideReview();
  const [action, setAction] = useState<DecisionRequestDecision | null>(null);
  const [text, setText] = useState("");
  const [error, setError] = useState("");
  const busy = mutation.isPending;
  async function decide() {
    if (!action || busy) return;
    const value = text.trim();
    if (action !== "APPROVE" && !value) return;
    setError("");
    try {
      await mutation.mutateAsync({
        request: id,
        data: {
          decision: action,
          reason: action === "DECLINE" ? value : undefined,
          question: action === "REQUEST_INFORMATION" ? value : undefined,
        },
      });
      setAction(null);
      await reload();
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setAction(null);
        setError(
          "The request changed or a workspace already exists. Review the latest details before deciding.",
        );
        await reload();
      } else if (err instanceof ApiError && err.status === 401) {
        window.location.replace(signInUrl(window.location.pathname));
      } else if (err instanceof ApiError && err.status === 403) {
        setError("You no longer have permission to review this request.");
      } else {
        setError("Couldn’t save your decision. Please try again.");
      }
    }
  }
  return (
    <section className={card}>
      <h2 className="font-semibold text-lg">Review decision</h2>
      {item.status === "PENDING_REVIEW" ? (
        <>
          <p className="text-sm text-muted-foreground leading-6">
            Confirm the representative’s authority through an official campus
            contact before approving.
          </p>
          {(Object.keys(actions) as DecisionRequestDecision[]).map((key) => {
            const { title, icon: Icon, variant } = actions[key];
            return (
              <Button
                key={key}
                className="w-full h-11 mb-3"
                variant={variant}
                disabled={busy}
                onClick={() => {
                  setAction(key);
                  setError("");
                  setText("");
                }}
              >
                <Icon />
                {title}
              </Button>
            );
          })}
        </>
      ) : item.status === "NEEDS_INFORMATION" ? (
        <p className="text-sm text-muted-foreground">
          Waiting for the representative to reply. The request will return to
          the queue automatically.
        </p>
      ) : (
        <div className="text-sm space-y-3">
          <p>Reviewed by {item.reviewer}</p>
          <p className="text-muted-foreground">{displayDate(item.decidedAt)}</p>
          {item.reason && <p className="whitespace-pre-wrap">{item.reason}</p>}
          {item.workspaceUrl && (
            <p className="text-primary">{item.workspaceUrl}</p>
          )}
        </div>
      )}
      {!action && error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}
      <Dialog
        open={!!action}
        onOpenChange={(open) => {
          if (!open && !busy) {
            setAction(null);
            setError("");
          }
        }}
      >
        {action && (
          <DialogContent>
            <DialogTitle>{actions[action].title}</DialogTitle>
            <DialogDescription>{actions[action].detail}</DialogDescription>
            <div className="bg-muted p-4 rounded-lg text-sm wrap-anywhere">
              <strong>{item.campusName}</strong>
              <p>{item.email}</p>
            </div>
            <form
              className="space-y-4"
              onSubmit={(e) => {
                e.preventDefault();
                void decide();
              }}
            >
              {action !== "APPROVE" && (
                <>
                  <Label htmlFor="review-message">
                    {action === "DECLINE"
                      ? "Reason for declining"
                      : "Question for the representative"}
                  </Label>
                  <Textarea
                    id="review-message"
                    className="min-h-28"
                    required
                    value={text}
                    onChange={(e) => setText(e.target.value)}
                  />
                </>
              )}
              {error && (
                <p role="alert" className="text-destructive text-sm">
                  {error}
                </p>
              )}
              <div className="flex justify-end gap-3">
                <Button
                  variant="outline"
                  type="button"
                  disabled={busy}
                  onClick={() => {
                    setAction(null);
                    setError("");
                  }}
                >
                  Cancel
                </Button>
                <Button
                  type="submit"
                  disabled={busy || (action !== "APPROVE" && !text.trim())}
                  variant={action === "DECLINE" ? "destructive" : "default"}
                >
                  {busy
                    ? "Saving…"
                    : action === "REQUEST_INFORMATION"
                      ? "Send question"
                      : actions[action].title}
                </Button>
              </div>
            </form>
          </DialogContent>
        )}
      </Dialog>
    </section>
  );
}

export default function Review({ email, id }: { email: string; id: string }) {
  const review = useGetReview(id, {
    query: { retry: false, gcTime: 0, refetchInterval: 30000 },
  });
  const item = review.data;
  return (
    <Console email={email}>
      <Link
        href="/platform"
        className="text-sm text-primary inline-flex gap-2 items-center mb-6 hover:underline"
      >
        <ArrowLeft className="size-4" />
        All requests
      </Link>
      {review.isError ? (
        <ReviewError error={review.error} retry={review.refetch} />
      ) : !item ? (
        <p aria-live="polite">Loading request…</p>
      ) : (
        <div className="wrap-anywhere">
          <div className="flex flex-wrap items-center gap-4 mb-7">
            <h1 className="text-3xl font-semibold tracking-tight">
              {item.campusName}
            </h1>
            {item.status && <RequestStatus status={item.status} />}
          </div>
          <div className="grid lg:grid-cols-[1fr_340px] gap-6 items-start">
            <div className="space-y-6">
              <section className={card}>
                <h2 className="text-lg font-semibold">Application details</h2>
                <dl className="grid sm:grid-cols-2 gap-6 text-sm">
                  {[
                    ["Representative", item.fullName],
                    ["Job title", item.jobTitle],
                    ["Work email", item.email],
                    ["Location", item.campusLocation],
                    ["Official website", item.officialWebsite],
                    ["Submitted", displayDate(item.createdAt)],
                  ].map(([label, value]) => (
                    <div key={label}>
                      <dt className="text-muted-foreground mb-1">{label}</dt>
                      <dd className="font-medium">
                        {label === "Official website" &&
                        value &&
                        /^https?:\/\//i.test(value) ? (
                          <a
                            href={value}
                            rel="noreferrer"
                            target="_blank"
                            className="text-primary hover:underline"
                          >
                            {value} <ArrowUpRight className="inline size-4" />
                          </a>
                        ) : (
                          value
                        )}
                      </dd>
                    </div>
                  ))}
                </dl>
              </section>
              <section className={card}>
                <h2 className="text-lg font-semibold">Clarification history</h2>
                {!item.clarificationHistory?.length ? (
                  <p className="text-sm text-muted-foreground">
                    No questions have been asked.
                  </p>
                ) : (
                  item.clarificationHistory.map((round) => (
                    <article
                      key={round.askedAt}
                      className="text-sm space-y-3 border-t pt-4"
                    >
                      <p className="text-xs text-muted-foreground">
                        {round.askedBy} · {displayDate(round.askedAt)}
                      </p>
                      <p className="whitespace-pre-wrap">{round.question}</p>
                      {round.reply ? (
                        <div className="rounded-lg bg-secondary p-4">
                          <p className="text-xs text-muted-foreground mb-2">
                            {item.fullName} · {displayDate(round.repliedAt)}
                          </p>
                          <p className="whitespace-pre-wrap">{round.reply}</p>
                        </div>
                      ) : (
                        <p className="text-muted-foreground">Awaiting reply</p>
                      )}
                    </article>
                  ))
                )}
              </section>
            </div>
            <DecisionPanel item={item} id={id} reload={review.refetch} />
          </div>
        </div>
      )}
    </Console>
  );
}
