"use client";
import { RefreshCw } from "lucide-react";
import Image from "next/image";
import type { ReactNode } from "react";
import { signInUrl } from "@/account-routing";
import { ApiError } from "@/api/request";
import { AccountMenu } from "@/components/account-menu";
import { ThemeToggle } from "@/components/theme-toggle";
import { Button } from "@/components/ui/button";

export function ReviewError({
  error,
  retry,
}: {
  error: unknown;
  retry: () => void;
}) {
  const status = error instanceof ApiError ? error.status : 0;
  return (
    <div role="alert" className="rounded-xl bg-card p-8 text-center space-y-4">
      <p>
        {status === 401
          ? "Your session expired."
          : status === 403
            ? "Platform access is required."
            : status === 404
              ? "This request is unavailable."
              : "Couldn’t load the review. Check your connection and try again."}
      </p>
      {status === 401 ? (
        <Button
          onClick={() =>
            window.location.replace(signInUrl(window.location.pathname))
          }
        >
          Sign in
        </Button>
      ) : (
        <Button variant="outline" onClick={retry}>
          <RefreshCw />
          Retry
        </Button>
      )}
    </div>
  );
}

export function displayDate(value?: string) {
  return value
    ? new Date(value).toLocaleString("en-GB", {
        day: "numeric",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      })
    : "";
}
export function Console({
  email,
  children,
}: {
  email: string;
  children: ReactNode;
}) {
  const wrap = "mx-auto max-w-6xl w-[92%]";
  return (
    <div className="bg-muted/60 min-h-dvh">
      <header className="bg-background border-b">
        <div className={`${wrap} flex items-center h-18 gap-1 sm:gap-4`}>
          <Image
            src="/campusdesk-logo.png"
            width={183}
            height={61}
            alt="CampusDesk"
            className="brand-logo -ml-2 w-36 sm:w-46"
          />
          <div className="ml-auto">
            <ThemeToggle />
          </div>
          <AccountMenu email={email} />
        </div>
      </header>
      <main className={`${wrap} py-8 sm:py-10`}>{children}</main>
    </div>
  );
}
