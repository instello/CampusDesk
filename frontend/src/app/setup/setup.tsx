"use client";
import {
  ArrowRight,
  Building2,
  Check,
  LoaderCircle,
  LogOut,
  RefreshCw,
  Send,
} from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
import type { Item } from "@/api/generated/models";
import {
  useListMyRequests,
  useReplyToClarification,
  useSignOutCampus,
  useSubmit,
} from "@/api/generated/platform";
import { ApiError } from "@/api/request";
import SignInForm from "@/components/email-sign-in";
import { RequestStatus, WorkspaceLink } from "@/components/request-status";
import { ThemeToggle } from "@/components/theme-toggle";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";

function isSignedOut(error: unknown) {
  return error instanceof ApiError && error.status === 401;
}

const steps = ["Verify work email", "Campus details", "Request status"];
function Progress({ step }: { step: number }) {
  return (
    <aside className="relative flex flex-col justify-between overflow-hidden rounded-3xl bg-linear-to-br from-primary/5 via-primary/10 to-primary/20 lg:min-h-[570px]">
      <div className="p-6 sm:p-10 lg:p-12">
        <p className="text-xs uppercase tracking-[.18em] text-secondary-foreground font-semibold mb-3">
          Campus registration
        </p>
        <h1 className="font-semibold text-3xl lg:text-[2.6rem] tracking-tight leading-[1.12]">
          Set up your campus
        </h1>
        <ol className="mt-6 lg:mt-9 space-y-4 max-lg:flex max-lg:gap-2 max-lg:space-y-0">
          {steps.map((label, i) => (
            <li
              key={label}
              aria-current={step === i ? "step" : undefined}
              className={`flex items-center gap-3 text-sm font-medium max-lg:flex-1 max-lg:flex-col max-lg:text-center max-lg:text-xs ${i > step ? "text-muted-foreground" : ""}`}
            >
              <span
                className={`size-8 grid place-items-center rounded-full tabular-nums ${i <= step ? "bg-primary text-primary-foreground" : "bg-background/60 border"}`}
              >
                {i < step ? <Check className="size-4" /> : i + 1}
              </span>
              {label}
            </li>
          ))}
        </ol>
      </div>
      <Image
        alt=""
        width={540}
        height={210}
        className="campus-art hidden lg:block w-full"
        src="/campus.svg"
      />
    </aside>
  );
}
const fields = [
  ["fullName", "Full name", "Sam Lee", "name"],
  ["jobTitle", "Job title", "Registrar", "organization-title"],
  ["campusName", "Campus name", "Example College", "organization"],
  ["officialWebsite", "Official website", "https://example.edu", "url"],
  [
    "campusLocation",
    "Campus location",
    "City, state or region",
    "address-level2",
  ],
] as const;

function Details({
  send,
  busy,
}: {
  send: (values: FormData) => void;
  busy: boolean;
}) {
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        send(new FormData(e.currentTarget));
      }}
    >
      <h2 className="text-3xl font-semibold tracking-tight">
        Tell us about your campus
      </h2>
      <p className="mt-3 text-muted-foreground text-sm leading-6">
        We’ll use these details to confirm your role. You can submit one request
        per verified email.
      </p>
      <fieldset disabled={busy} className="grid sm:grid-cols-2 gap-5 mt-7">
        {fields.map(([name, label, placeholder, auto], index) => (
          <div key={name} className={index >= 2 ? "sm:col-span-2" : ""}>
            <Label htmlFor={name} className="mb-2">
              {label}
            </Label>
            <Input
              className="h-11"
              required
              id={name}
              name={name}
              maxLength={name === "officialWebsite" ? undefined : 255}
              type={name === "officialWebsite" ? "url" : "text"}
              pattern={name === "officialWebsite" ? "https?://.+" : ".*\\S.*"}
              title={
                name === "officialWebsite"
                  ? "Include https:// or http://"
                  : "Enter a value"
              }
              placeholder={placeholder}
              autoComplete={auto}
            />
          </div>
        ))}
        <Button className="w-full h-11 mt-1 sm:col-span-2" type="submit">
          {busy ? "Submitting…" : "Submit request"}
          <ArrowRight />
        </Button>
      </fieldset>
    </form>
  );
}

function Tracking({
  item,
  send,
  busy,
  refresh,
}: {
  item: Item;
  send: (s: string) => void;
  busy: boolean;
  refresh: () => void;
}) {
  const [reply, setReply] = useState("");
  if (!item.status || !item.id)
    return (
      <p role="alert">Unable to read your request. Please reload this page.</p>
    );
  return (
    <section className="space-y-5 wrap-anywhere">
      <RequestStatus status={item.status} />
      <h2 className="text-3xl tracking-tight font-semibold">
        {item.campusName}
      </h2>
      {item.status === "PENDING_REVIEW" && (
        <p className="text-muted-foreground leading-7">
          Your request is in the review queue. We’ll email you when there’s a
          decision or if we need more information.
        </p>
      )}
      {item.status === "NEEDS_INFORMATION" && (
        <form
          className="space-y-4"
          onSubmit={(e) => {
            e.preventDefault();
            if (reply.trim()) send(reply.trim());
          }}
        >
          <div className="bg-muted p-5 rounded-xl">
            <p className="text-sm text-muted-foreground mb-2">
              Question from the review team
            </p>
            <p className="whitespace-pre-wrap">{item.question}</p>
          </div>
          <Label htmlFor="reply">Your reply</Label>
          <Textarea
            id="reply"
            value={reply}
            onChange={(e) => setReply(e.target.value)}
            required
            className="min-h-28"
            placeholder="Add the details requested above…"
          />
          <Button
            type="submit"
            className="h-11 w-full"
            disabled={busy || !reply.trim()}
          >
            <Send />
            {busy ? "Sending…" : "Send reply"}
          </Button>
        </form>
      )}
      {item.status === "DECLINED" && (
        <div className="rounded-xl p-5 bg-muted">
          <p className="text-sm text-muted-foreground mb-2">
            Reason for decline
          </p>
          <p className="whitespace-pre-wrap">{item.reason}</p>
        </div>
      )}
      {item.status === "APPROVED" && (
        <>
          <p>
            Your workspace is ready. Sign in with the same work email to access
            it as Campus Admin.
          </p>
          {item.workspaceUrl && <WorkspaceLink url={item.workspaceUrl} />}
        </>
      )}
      <div className="border-t pt-4">
        <Button variant="ghost" disabled={busy} onClick={refresh}>
          <RefreshCw />
          Refresh status
        </Button>
      </div>
    </section>
  );
}

export default function Setup() {
  const list = useListMyRequests({
    query: {
      retry: false,
      gcTime: 0,
      // Retrying a signed-out session unmounts the code form while pending.
      refetchOnWindowFocus: (query) => !isSignedOut(query.state.error),
      refetchOnReconnect: (query) => !isSignedOut(query.state.error),
      refetchInterval: (query) =>
        query.state.data?.items?.length ? 30000 : false,
    },
  });
  const submit = useSubmit(),
    reply = useReplyToClarification(),
    logout = useSignOutCampus();
  const [message, setMessage] = useState("");
  const signedOut = isSignedOut(list.error);
  const active = !!list.data && !list.isError;
  const item = list.data?.items?.[0];
  const busy = submit.isPending || reply.isPending || logout.isPending;
  const refresh = async () => {
    setMessage("");
    await list.refetch();
  };
  function failed(error: unknown) {
    if (error instanceof ApiError) {
      if (error.status === 401) {
        window.location.replace("/setup");
        return;
      }
      if (error.status === 409 || error.status === 404) {
        void refresh();
        return;
      }
      if (error.status === 400) {
        setMessage(
          "Check the fields and enter a full website address, including https://.",
        );
        return;
      }
    }
    setMessage("Unable to save your changes. Please try again.");
  }
  function apply(values: FormData) {
    const value = (key: string) => String(values.get(key) ?? "").trim();
    setMessage("");
    submit.mutate(
      {
        data: {
          fullName: value("fullName"),
          jobTitle: value("jobTitle"),
          campusName: value("campusName"),
          officialWebsite: value("officialWebsite"),
          campusLocation: value("campusLocation"),
        },
      },
      { onSuccess: refresh, onError: failed },
    );
  }
  return (
    <div className="min-h-dvh">
      <header className="mx-auto max-w-6xl px-5 flex items-center gap-3 h-20">
        <Link href="/" className="mr-auto">
          <Image
            src="/campusdesk-logo.png"
            className="brand-logo w-40 sm:w-48"
            width={192}
            height={64}
            alt="CampusDesk"
          />
        </Link>
        <ThemeToggle />
        {list.data && (
          <Button
            variant="outline"
            disabled={busy}
            onClick={() =>
              logout.mutate(undefined, {
                onSuccess: () => window.location.replace("/setup"),
                onError: () => setMessage("Unable to sign out. Try again."),
              })
            }
          >
            <LogOut />
            Sign out
          </Button>
        )}
      </header>
      <main className="mx-auto px-5 max-w-6xl py-4 lg:py-12 grid items-stretch lg:grid-cols-[.93fr_1fr] gap-8 lg:gap-16">
        <Progress step={active ? (item ? 2 : 1) : 0} />
        <div className="min-w-0 flex items-center justify-center pb-8 lg:pb-0">
          <div
            className={`w-full mx-auto ${signedOut ? "max-w-sm" : "max-w-md"}`}
          >
            {list.isPending ? (
              <p aria-live="polite" className="flex gap-3">
                <LoaderCircle className="animate-spin" />
                Checking your session…
              </p>
            ) : signedOut ? (
              <SignInForm flow="setup" />
            ) : list.isError ? (
              <div className="space-y-5">
                <Building2 />
                <h2 className="text-xl font-semibold">
                  We couldn’t load your request
                </h2>
                <Button onClick={refresh}>Try again</Button>
              </div>
            ) : item ? (
              <Tracking
                key={item.question ?? item.id}
                item={item}
                busy={busy || list.isFetching}
                refresh={refresh}
                send={(value) => {
                  if (item.id) {
                    setMessage("");
                    reply.mutate(
                      { request: item.id, data: { reply: value } },
                      { onSuccess: refresh, onError: failed },
                    );
                  }
                }}
              />
            ) : (
              <Details send={apply} busy={busy} />
            )}
            {message && (
              <p role="alert" className="text-destructive mt-4 text-sm">
                {message}
              </p>
            )}
          </div>
        </div>
      </main>
    </div>
  );
}
