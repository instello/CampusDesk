"use client";

import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import {
  ArrowBigUp,
  CheckCircle2,
  ChevronRight,
  CircleDot,
  Plus,
  Ticket,
} from "lucide-react";
import { useEffect, useState } from "react";
import type { ListTicketsStatus, TicketItem } from "@/api/generated/models";
import {
  getListTicketsUrl,
  getTicket,
  listTickets,
  resolveTicket,
  setTicketUpvote,
  submitTicket,
} from "@/api/generated/platform";
import { ApiError } from "@/api/request";
import { Button } from "./ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "./ui/dialog";
import { Input } from "./ui/input";
import { Textarea } from "./ui/textarea";

function message(error: unknown) {
  if (error instanceof ApiError) {
    if (error.status === 409)
      return "Another admin has already resolved this ticket.";
    if (error.status === 401 || error.status === 403)
      return "Reload the workspace to check your access.";
    if (error.status === 400) {
      const field = error.errors[0]?.target;
      if (field === "subject") return "Enter a subject for your ticket.";
      if (field === "description")
        return "Describe the issue before submitting.";
      if (field === "summary") return "Enter a resolution summary.";
      return "Check the required fields and try again.";
    }
  }
  return "Couldn’t complete the request. Please try again.";
}

function Status({ status }: Pick<TicketItem, "status">) {
  return status === "OPEN" ? (
    <span className="inline-flex items-center gap-1 text-xs font-medium text-muted-foreground">
      <CircleDot className="size-3.5" />
      Open
    </span>
  ) : (
    <span className="inline-flex items-center gap-1 text-xs font-medium text-primary">
      <CheckCircle2 className="size-3.5" />
      Resolved
    </span>
  );
}

function date(value?: string) {
  return (
    value &&
    new Date(value).toLocaleString(undefined, {
      dateStyle: "medium",
      timeStyle: "short",
    })
  );
}

export function Tickets({
  campus,
  admin = false,
}: {
  campus: string;
  admin?: boolean;
}) {
  const client = useQueryClient();
  const [status, setStatus] = useState<ListTicketsStatus>();
  const [mine, setMine] = useState(false);
  const [selected, setSelected] = useState<string>();
  const creating = selected === "new";
  const key = ["tickets", campus];
  useEffect(() => {
    if (typeof EventSource === "undefined") return;
    const stream = new EventSource(`${getListTicketsUrl(campus)}/events`);
    const refreshTickets = () => {
      void client.invalidateQueries({ queryKey: ["tickets", campus] });
    };
    // Catch changes between the initial read and subscription, and during reconnects.
    stream.onopen = refreshTickets;
    stream.onmessage = refreshTickets;
    return () => stream.close();
  }, [campus, client]);

  const feed = useInfiniteQuery({
    queryKey: [...key, "feed", status, mine],
    initialPageParam: undefined as string | undefined,
    queryFn: ({ pageParam, signal }) =>
      listTickets(
        campus,
        { status, view: mine ? "MINE" : "ALL", cursor: pageParam },
        { signal },
      ),
    getNextPageParam: (page) => page.nextCursor ?? undefined,
    retry: false,
    gcTime: 0,
    refetchInterval: 30000,
  });
  const detail = useQuery({
    queryKey: [...key, "detail", selected],
    enabled: !!selected && !creating,
    queryFn: ({ signal }) => getTicket(campus, selected ?? "", { signal }),
    retry: false,
    gcTime: 0,
    refetchInterval: (query) =>
      query.state.data?.status === "OPEN" ? 5000 : false,
  });
  const refresh = () => client.invalidateQueries({ queryKey: key });
  const create = useMutation({
    mutationFn: (data: { subject: string; description: string }) =>
      submitTicket(campus, data),
    onSuccess: (ticket) => {
      setStatus(undefined);
      setSelected(ticket.id);
      return refresh();
    },
  });
  const vote = useMutation({
    mutationFn: (ticket: TicketItem) =>
      setTicketUpvote(campus, ticket.id ?? "", {
        upvoted: !ticket.upvotedByCurrentUser,
      }),
    onSuccess: refresh,
  });
  const resolve = useMutation({
    mutationFn: (summary: string) =>
      resolveTicket(campus, selected ?? "", { summary }),
    onSuccess: refresh,
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) void refresh();
    },
  });
  const busy = create.isPending || resolve.isPending || vote.isPending;
  const items = feed.data?.pages.flatMap((page) => page.items ?? []) ?? [];
  const ticket = detail.isError ? undefined : detail.data;
  function votes(item: TicketItem) {
    const content = (
      <>
        <ArrowBigUp
          className={
            item.upvotedByCurrentUser ? "size-4 fill-current" : "size-4"
          }
        />
        {item.upvoteCount}
      </>
    );
    return admin ? (
      <span
        className="flex min-w-14 items-center gap-1 text-sm text-muted-foreground"
        title="Upvotes"
      >
        {content}
      </span>
    ) : (
      <Button
        variant={item.upvotedByCurrentUser ? "secondary" : "outline"}
        aria-pressed={item.upvotedByCurrentUser}
        aria-label={`Upvote ${item.subject}, ${item.upvoteCount} votes`}
        disabled={busy}
        className="min-w-14"
        onClick={() => vote.mutate(item)}
      >
        {content}
      </Button>
    );
  }
  function open(id?: string) {
    if (busy) return;
    create.reset();
    resolve.reset();
    vote.reset();
    setSelected(id);
  }
  return (
    <section className="space-y-5 wrap-anywhere">
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-2xl font-semibold tracking-tight">Tickets</h2>
        {!admin && (
          <Button size="lg" onClick={() => open("new")}>
            <Plus />
            New ticket
          </Button>
        )}
      </div>
      <div className="overflow-hidden rounded-xl border bg-card shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b px-4 py-3 sm:px-6">
          <div className="flex gap-1">
            {([undefined, "OPEN", "RESOLVED"] as const).map((value) => (
              <Button
                key={value ?? "all"}
                size="sm"
                variant={status === value ? "secondary" : "ghost"}
                aria-pressed={status === value}
                onClick={() => setStatus(value)}
              >
                {value === "OPEN" ? "Open" : value ? "Resolved" : "All"}
              </Button>
            ))}
          </div>
          {!admin && (
            <label className="flex items-center gap-2 text-sm font-medium">
              <input
                type="checkbox"
                className="size-4 accent-primary"
                checked={mine}
                onChange={(e) => setMine(e.target.checked)}
              />
              My tickets
            </label>
          )}
        </div>
        {feed.isPending ? (
          <output className="block p-8 text-center">Loading tickets…</output>
        ) : feed.isError ? (
          <div className="p-6" role="alert">
            {message(feed.error)}{" "}
            <Button variant="link" onClick={() => feed.refetch()}>
              Retry
            </Button>
          </div>
        ) : items.length === 0 ? (
          <div className="px-4 py-14 text-center">
            <Ticket className="mx-auto mb-4 size-8 text-primary" />
            <p className="font-medium">
              {mine || status ? "No matching tickets" : "No tickets yet"}
            </p>
            <p className="mt-1 text-sm text-muted-foreground">
              {mine || status
                ? "Try changing your filters."
                : admin
                  ? "Student reports will appear here."
                  : "Report a campus issue to get started."}
            </p>
          </div>
        ) : (
          <ul className="divide-y">
            {items.map((item) => (
              <li
                key={item.id}
                className="flex items-center gap-4 px-4 hover:bg-muted/40 sm:px-6"
              >
                {votes(item)}
                <button
                  type="button"
                  onClick={() => open(item.id)}
                  className="flex min-w-0 flex-1 cursor-pointer items-center gap-3 py-4 text-left"
                >
                  <span className="min-w-0 flex-1">
                    <span className="line-clamp-2 font-medium">
                      {item.subject}
                    </span>
                    <span className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
                      <Status status={item.status} />
                      {item.reference} · {date(item.updatedAt)}
                    </span>
                  </span>
                  <ChevronRight className="size-4 shrink-0 text-muted-foreground" />
                </button>
              </li>
            ))}
          </ul>
        )}
        {feed.hasNextPage && (
          <div className="border-t p-3 text-center">
            <Button
              variant="ghost"
              disabled={feed.isFetching}
              onClick={() => feed.fetchNextPage()}
            >
              Load more
            </Button>
          </div>
        )}
      </div>
      {vote.isError && !selected && <p role="alert">{message(vote.error)}</p>}
      <Dialog
        open={!!selected}
        onOpenChange={(value) => {
          if (!value) open();
        }}
      >
        <DialogContent
          className="max-h-[90dvh] overflow-y-auto wrap-anywhere"
          showCloseButton={!busy}
        >
          <DialogHeader>
            <DialogTitle className="pr-6">
              {creating ? "New ticket" : (ticket?.subject ?? "Ticket details")}
            </DialogTitle>
            <DialogDescription>
              {creating
                ? "Describe the issue for students and admins on this campus."
                : (ticket?.reference ?? "Campus ticket")}
            </DialogDescription>
          </DialogHeader>
          {creating ? (
            <form
              className="grid gap-4"
              onSubmit={(e) => {
                e.preventDefault();
                const data = new FormData(e.currentTarget);
                if (!busy)
                  create.mutate({
                    subject: String(data.get("subject")),
                    description: String(data.get("description")),
                  });
              }}
            >
              <label
                htmlFor="ticket-subject"
                className="grid gap-2 text-sm font-medium"
              >
                Subject
                <Input
                  id="ticket-subject"
                  name="subject"
                  required
                  disabled={busy}
                />
              </label>
              <label
                htmlFor="ticket-description"
                className="grid gap-2 text-sm font-medium"
              >
                Description
                <Textarea
                  id="ticket-description"
                  name="description"
                  className="min-h-28"
                  required
                  disabled={busy}
                />
              </label>
              {create.isError && <p role="alert">{message(create.error)}</p>}
              <Button type="submit" disabled={busy}>
                Submit ticket
              </Button>
            </form>
          ) : detail.isError ? (
            <p role="alert">{message(detail.error)}</p>
          ) : !ticket ? (
            <output>Loading ticket…</output>
          ) : (
            <>
              <div className="flex items-center justify-between">
                <Status status={ticket.status} />
                {votes(ticket)}
              </div>
              <p className="whitespace-pre-wrap text-sm leading-6">
                {ticket.description}
              </p>
              {vote.isError && <p role="alert">{message(vote.error)}</p>}
              {ticket.resolution ? (
                <div className="space-y-2 rounded-xl bg-secondary p-4 text-sm">
                  <h3 className="font-semibold">Resolution</h3>
                  <p className="whitespace-pre-wrap">
                    {ticket.resolution.summary}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {ticket.resolution.resolvedBy?.name} ·{" "}
                    {date(ticket.resolution.resolvedAt)}
                  </p>
                </div>
              ) : (
                admin &&
                ticket.status === "OPEN" && (
                  <form
                    className="grid gap-4 border-t pt-4"
                    onSubmit={(e) => {
                      e.preventDefault();
                      if (!busy)
                        resolve.mutate(
                          String(new FormData(e.currentTarget).get("summary")),
                        );
                    }}
                  >
                    <label
                      htmlFor="ticket-summary"
                      className="grid gap-2 text-sm font-medium"
                    >
                      Resolution summary
                      <Textarea
                        id="ticket-summary"
                        name="summary"
                        required
                        disabled={busy}
                      />
                    </label>
                    <Button type="submit" disabled={busy}>
                      Resolve ticket
                    </Button>
                  </form>
                )
              )}
              {resolve.isError && <p role="alert">{message(resolve.error)}</p>}
            </>
          )}
        </DialogContent>
      </Dialog>
    </section>
  );
}
