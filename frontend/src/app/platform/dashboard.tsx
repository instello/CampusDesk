"use client";
import {
  Building2,
  ChevronRight,
  Inbox,
  RefreshCw,
  Search,
} from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import type { ItemStatus } from "@/api/generated/models";
import { useListReviews } from "@/api/generated/platform";
import { ApiError } from "@/api/request";
import { RequestStatus, statuses } from "@/components/request-status";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Console, displayDate, ReviewError } from "./console";

export default function Dashboard({ email }: { email: string }) {
  const [filter, setFilter] = useState<ItemStatus | "ALL">("ALL");
  const [query, setQuery] = useState("");
  const queue = useListReviews(undefined, {
    query: {
      retry: false,
      refetchInterval: 30000,
      gcTime: 0,
      // Keep expected access failures inline. Escalate initial server outages.
      throwOnError: (error, query) =>
        !query.state.data && error instanceof ApiError && error.status >= 500,
    },
  });
  const rows = queue.data?.items ?? [];
  const visible = rows.filter(
    (row) =>
      (filter === "ALL" || row.status === filter) &&
      [row.campusName, row.campusLocation, row.email, row.fullName].some(
        (field) => field?.toLowerCase().includes(query.trim().toLowerCase()),
      ),
  );
  return (
    <Console email={email}>
      <div className="flex items-center justify-between mb-7 gap-4">
        <div>
          <p className="text-sm text-primary font-semibold mb-2">
            Platform console
          </p>
          <h1 className="text-3xl font-semibold tracking-tight">
            Campus requests
          </h1>
        </div>
        <Button
          variant="outline"
          onClick={() => queue.refetch()}
          disabled={queue.isFetching}
        >
          <RefreshCw className={queue.isFetching ? "animate-spin" : ""} />
          Refresh
        </Button>
      </div>
      {queue.isError ? (
        <ReviewError error={queue.error} retry={queue.refetch} />
      ) : (
        <>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3 sm:gap-5 mb-7">
            {(Object.keys(statuses) as ItemStatus[]).map((status) => {
              const { label, icon: Icon, style } = statuses[status];
              return (
                <button
                  key={status}
                  type="button"
                  aria-pressed={filter === status}
                  onClick={() => setFilter(filter === status ? "ALL" : status)}
                  className="text-left p-4 sm:p-5 border rounded-2xl bg-card shadow-xs hover:border-primary/50 aria-pressed:border-primary aria-pressed:ring-1 aria-pressed:ring-primary"
                >
                  <span className="flex justify-between items-center text-3xl font-semibold tabular-nums">
                    {queue.isPending
                      ? "–"
                      : rows.filter((row) => row.status === status).length}
                    <span className={`p-2 rounded-lg ${style}`}>
                      <Icon className="size-5" />
                    </span>
                  </span>
                  <span className="block text-sm mt-2 font-medium text-muted-foreground">
                    {label}
                  </span>
                </button>
              );
            })}
          </div>
          <section className="bg-card border rounded-2xl overflow-hidden shadow-xs">
            <div className="p-5 flex flex-wrap gap-4 items-center justify-between">
              <div className="flex items-center gap-3">
                <h2 className="text-lg font-semibold">
                  {filter === "ALL" ? "All requests" : statuses[filter].label}
                </h2>
                {filter !== "ALL" && (
                  <Button variant="link" onClick={() => setFilter("ALL")}>
                    Show all
                  </Button>
                )}
              </div>
              <div className="relative w-full sm:w-80">
                <Search className="absolute left-3 top-3 size-4 text-muted-foreground" />
                <Input
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                  type="search"
                  className="pl-9 h-10"
                  aria-label="Search requests"
                  placeholder="Search campus or representative"
                />
              </div>
            </div>
            <div className="hidden lg:grid grid-cols-[1.35fr_1fr_0.8fr_0.8fr_1rem] gap-5 bg-muted/60 px-6 py-3 border-t text-xs font-medium text-muted-foreground">
              <span>Campus</span>
              <span>Representative</span>
              <span>Status</span>
              <span>Last updated</span>
            </div>
            {queue.isPending ? (
              <p className="p-12 text-center" aria-live="polite">
                Loading requests…
              </p>
            ) : visible.length === 0 ? (
              <div className="border-t py-16 px-6 text-center">
                <Inbox className="mx-auto text-primary mb-3 size-8" />
                <h3 className="font-semibold">
                  {rows.length ? "No matching requests" : "No requests yet"}
                </h3>
                <p className="text-sm text-muted-foreground mt-1">
                  {rows.length
                    ? "Try another search or status."
                    : "New campus requests will appear here for review."}
                </p>
              </div>
            ) : (
              visible.map((row) => (
                <Link
                  href={`/platform/requests/${row.id}`}
                  key={row.id}
                  className="grid grid-cols-[1fr_auto] lg:grid-cols-[1.35fr_1fr_0.8fr_0.8fr_1rem] items-center gap-3 lg:gap-5 px-5 lg:px-6 py-5 border-t hover:bg-muted/50 transition-colors text-sm wrap-anywhere"
                >
                  <div className="flex items-center gap-3 max-sm:col-span-2">
                    <span className="rounded-xl p-3 bg-secondary text-primary">
                      <Building2 className="size-5" />
                    </span>
                    <div>
                      <p className="font-semibold">{row.campusName}</p>
                      <p className="text-muted-foreground mt-1 text-xs">
                        {row.campusLocation}
                      </p>
                    </div>
                  </div>
                  <div className="max-lg:hidden">
                    <p className="font-medium">{row.fullName}</p>
                    <p className="text-muted-foreground mt-1 text-xs">
                      {row.email}
                    </p>
                  </div>
                  <div>
                    {row.status && <RequestStatus status={row.status} />}
                  </div>
                  <time className="text-xs text-muted-foreground">
                    {displayDate(row.updatedAt)}
                  </time>
                  <ChevronRight className="size-4 text-muted-foreground max-sm:hidden" />
                </Link>
              ))
            )}
          </section>
        </>
      )}
    </Console>
  );
}
