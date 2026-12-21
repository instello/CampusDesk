import { ArrowRight, Building2, ShieldCheck } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { redirect } from "next/navigation";
import { Suspense } from "react";
import {
  chooseDestination,
  destinations,
  signInUrl,
  type WorkspaceEntry,
} from "@/account-routing";
import type { SessionResponse } from "@/api/generated/models";
import { listMyRequests, session } from "@/api/generated/server";
import { ApiError } from "@/api/request";
import SignInForm from "./email-sign-in";
import SignOut from "./sign-out";
import { ThemeToggle } from "./theme-toggle";

type Props = {
  page: "/sign-in" | "/workspaces" | "/getting-started";
  searchParams?: Promise<{ next?: string | string[] }>;
};

export default function AccountEntry(props: Props) {
  return (
    <main className="min-h-dvh grid place-items-center bg-linear-to-b from-secondary to-background px-4 py-16">
      <div className="absolute top-4 right-4">
        <ThemeToggle />
      </div>
      <div className="bg-card w-full max-w-md rounded-3xl shadow-sm border p-7 sm:p-10">
        <Link href="/">
          <Image
            src="/campusdesk-logo.png"
            alt="CampusDesk"
            width={174}
            height={58}
            className="brand-logo -ml-2 mb-7"
          />
        </Link>
        <Suspense fallback={<p>Checking your session…</p>}>
          <SessionGate {...props} />
        </Suspense>
      </div>
    </main>
  );
}

async function hasSetupRequest() {
  const requests = await listMyRequests();
  return Boolean(requests.items?.length);
}

async function SessionGate({ page, searchParams }: Props) {
  const next = (await searchParams)?.next;
  let account: SessionResponse;
  let entries: WorkspaceEntry[];
  let target: string;
  try {
    account = await session();
    entries = destinations(account);
    target = await chooseDestination(entries, next, hasSetupRequest);
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      if (page !== "/sign-in") redirect(signInUrl(page));
      return <SignInForm />;
    }
    return (
      <p role="alert">
        We couldn’t load your account. Please reload this page to try again.
      </p>
    );
  }

  // Next.js uses a thrown signal for redirects. Keep it outside the API error handler.
  if (target !== page) redirect(target);
  return <WorkspacePanel email={account.email} entries={entries} />;
}

function WorkspacePanel({
  email,
  entries,
}: {
  email: SessionResponse["email"];
  entries: WorkspaceEntry[];
}) {
  return (
    <section className="space-y-6">
      <div>
        <h1 className="text-3xl font-semibold tracking-tight">
          {entries.length ? "Choose a workspace" : "Welcome to CampusDesk"}
        </h1>
        <p className="text-sm text-muted-foreground mt-2 break-all">
          Signed in as {email}
        </p>
      </div>
      {entries.length ? (
        <nav className="space-y-3" aria-label="Workspaces">
          {entries.map((entry) => {
            const Icon = entry.href === "/platform" ? ShieldCheck : Building2;
            return (
              <Link
                key={entry.href}
                href={entry.href}
                className="flex items-center gap-4 rounded-xl border p-4 hover:bg-muted transition-colors"
              >
                <Icon className="text-primary shrink-0" />
                <span className="min-w-0 break-words">
                  <strong>{entry.name}</strong>
                  <span className="block text-sm text-muted-foreground">
                    {entry.role}
                  </span>
                </span>
                <ArrowRight className="ml-auto size-4 shrink-0" />
              </Link>
            );
          })}
        </nav>
      ) : (
        <div className="space-y-3 text-sm leading-6">
          <p>
            You haven’t joined a campus yet. If you have an invitation, open the
            link in your email. Otherwise, contact your campus administrator for
            access.
          </p>
          <p>
            Representing your institution? Request a workspace to get started.
          </p>
        </div>
      )}
      <Link
        href="/setup"
        className="flex items-center gap-2 text-primary font-medium"
      >
        {entries.length
          ? "Campus setup and request status"
          : "Set up your campus"}{" "}
        <ArrowRight className="size-4" />
      </Link>
      <SignOut />
    </section>
  );
}
