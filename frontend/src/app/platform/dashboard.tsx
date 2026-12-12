"use client";
import {
  Building2,
  Check,
  ChevronRight,
  CircleX,
  Clock3,
  Landmark,
  LogOut,
  MessageCircleQuestion,
  Search,
} from "lucide-react";
import Image from "next/image";
import { useState } from "react";
import { useSignOut } from "@/api/generated/platform";
import { ThemeToggle } from "@/components/theme-toggle";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";

const filters = [
  "All",
  "Pending review",
  "Needs information",
  "Approved",
  "Declined",
] as const;
type Status = Exclude<(typeof filters)[number], "All">;
type Campus = {
  name: string;
  city: string;
  contact: string;
  role: string;
  domain: string;
  status: Status;
  note?: string;
};
const samples: Campus[] = [
  {
    name: "Lakeview Institute of Technology",
    city: "Bengaluru",
    contact: "Nisha Rao",
    role: "Registrar",
    domain: "lakeview.example",
    status: "Pending review",
  },
  {
    name: "Westbridge College",
    city: "Pune",
    contact: "Arjun Shah",
    role: "Principal",
    domain: "westbridge.example",
    status: "Pending review",
  },
  {
    name: "Riverside University",
    city: "Kochi",
    contact: "Diya Menon",
    role: "Deputy registrar",
    domain: "riverside.example",
    status: "Needs information",
    note: "Can you provide a letter confirming your authority to set up this workspace?",
  },
  {
    name: "Hillcrest School of Design",
    city: "Hyderabad",
    contact: "Kiran Roy",
    role: "Director",
    domain: "hillcrest.example",
    status: "Pending review",
  },
  {
    name: "Northfield College",
    city: "Chennai",
    contact: "Ravi Kumar",
    role: "Principal",
    domain: "northfield.example",
    status: "Approved",
  },
  {
    name: "Brookside University",
    city: "Mumbai",
    contact: "Anika Patel",
    role: "Registrar",
    domain: "brookside.example",
    status: "Approved",
  },
];
const stats = [
  { label: "Pending review", icon: Clock3, status: "Pending review" },
  {
    label: "Needs information",
    icon: MessageCircleQuestion,
    status: "Needs information",
  },
  { label: "Active campuses", icon: Building2, status: "Approved" },
] as const;
const actions = ["Approve", "Request information", "Decline"] as const;
type Action = (typeof actions)[number];
const outcomes: Record<Action, Status> = {
  Approve: "Approved",
  "Request information": "Needs information",
  Decline: "Declined",
};
function StateBadge({ status }: { status: Status }) {
  return (
    <Badge
      variant={
        status === "Approved"
          ? "default"
          : status === "Pending review"
            ? "secondary"
            : "outline"
      }
      className="rounded-full px-3 py-1"
    >
      {status}
    </Badge>
  );
}
export default function Dashboard({ email }: { email: string }) {
  const logout = useSignOut();
  const [rows, setRows] = useState(samples);
  const [filter, setFilter] = useState<(typeof filters)[number]>("All");
  const [query, setQuery] = useState("");
  const [selected, setSelected] = useState<Campus | null>(null);
  const [action, setAction] = useState<Action | null>(null);
  const [notice, setNotice] = useState("");
  const visible = rows.filter(
    (c) =>
      (filter === "All" || c.status === filter) &&
      [c.name, c.city, c.contact, c.domain].some((s) =>
        s.toLowerCase().includes(query.trim().toLowerCase()),
      ),
  );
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
          <div className="text-right hidden sm:block max-w-[45%]">
            <p className="font-medium text-sm truncate">{email}</p>
            <p className="text-xs text-muted-foreground">Platform admin</p>
          </div>
          <Button
            variant="outline"
            disabled={logout.isPending}
            onClick={() =>
              logout.mutate(undefined, {
                onSuccess: () => window.location.replace("/platform/sign-in"),
              })
            }
          >
            <LogOut />
            {logout.isPending ? "Signing out…" : "Sign out"}
          </Button>
        </div>
      </header>
      {logout.isError && (
        <p role="alert" className="p-4 text-center">
          Sign-out failed. Please try again.
        </p>
      )}
      <main className={`${wrap} py-9`}>
        <div className="flex items-center justify-between gap-3">
          <h1 className="text-3xl font-semibold tracking-tight">
            Platform overview
          </h1>
          <Badge variant="outline">Sample workspace data</Badge>
        </div>
        <div className="grid sm:grid-cols-3 gap-3 sm:gap-5 my-7">
          {stats.map(({ label, icon: Icon, status }) => (
            <Button
              key={status}
              variant="outline"
              aria-pressed={filter === status}
              onClick={() => {
                setFilter(filter === status ? "All" : status);
                setQuery("");
              }}
              className="rounded-xl h-auto justify-start gap-4 p-4 sm:p-6 aria-pressed:border-primary"
            >
              <span className="grid place-items-center rounded-xl size-11 bg-secondary text-primary">
                <Icon className="size-5" />
              </span>
              <span className="flex flex-1 justify-between items-center sm:items-start sm:flex-col gap-1 text-muted-foreground">
                {label}
                <strong className="text-2xl text-foreground">
                  {rows.filter((c) => c.status === status).length}
                </strong>
              </span>
            </Button>
          ))}
        </div>
        <section className="rounded-2xl border bg-background overflow-hidden">
          <div className="p-5 sm:p-6 flex flex-wrap items-center gap-4">
            <h2 className="text-xl font-semibold tracking-tight mr-auto">
              Workspace requests
            </h2>
            <div className="relative max-sm:w-full">
              <Search className="absolute left-3 top-2.5 size-4 text-muted-foreground" />
              <Input
                className="pl-9 h-9 sm:w-72"
                type="search"
                aria-label="Search requests"
                placeholder="Search campuses or people"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
              />
            </div>
          </div>
          <div className="px-5 sm:px-6 flex gap-2 pb-5 overflow-auto">
            {filters.map((s) => (
              <Button
                key={s}
                variant={filter === s ? "default" : "outline"}
                aria-pressed={filter === s}
                onClick={() => setFilter(s)}
              >
                {s}
              </Button>
            ))}
          </div>
          {notice && (
            <p aria-live="polite" className="bg-secondary px-6 py-3 text-sm">
              {notice}
            </p>
          )}
          {visible.map((c) => (
            <button
              type="button"
              key={c.domain}
              className="flex items-center text-left gap-3 sm:gap-5 px-5 sm:px-6 py-5 w-full border-t hover:bg-muted/60"
              onClick={() => {
                setSelected(c);
                setNotice("");
                setAction(null);
              }}
            >
              <span className="hidden sm:grid place-items-center size-11 rounded-lg bg-muted">
                <Landmark size={21} />
              </span>
              <span className="flex-1 font-medium text-sm sm:text-base">
                {c.name}
                <span className="block text-sm font-normal text-muted-foreground mt-1">
                  {c.city}
                </span>
              </span>
              <span className="hidden md:block text-sm w-1/4">
                {c.contact}
                <span className="block text-muted-foreground mt-1">
                  {c.role}
                </span>
              </span>
              <span className="sm:w-44">
                <StateBadge status={c.status} />
              </span>
              <ChevronRight className="size-4 text-muted-foreground shrink-0" />
            </button>
          ))}
          {!visible.length && (
            <p className="text-center text-muted-foreground border-t py-12">
              No matching requests
            </p>
          )}
        </section>
      </main>
      <Dialog
        open={!!selected}
        onOpenChange={(open) => {
          if (!open) setSelected(null);
        }}
      >
        <DialogContent className="sm:max-w-lg p-6 max-h-[90dvh] overflow-auto">
          {selected && (
            <>
              <DialogTitle className="pr-6">{selected.name}</DialogTitle>
              <DialogDescription>
                {selected.city} · www.{selected.domain}
              </DialogDescription>
              <StateBadge status={selected.status} />
              <div className="rounded-lg bg-muted p-4 text-sm">
                <p className="font-semibold">
                  {selected.contact} · {selected.role}
                </p>
                <p>
                  {selected.contact.split(" ")[0].toLowerCase()}@
                  {selected.domain}
                </p>
              </div>
              {selected.note && (
                <p className="text-sm wrap-break-word">{selected.note}</p>
              )}
              {selected.status === "Pending review" &&
                (!action ? (
                  <div className="flex flex-wrap gap-2">
                    {actions.map((a) => (
                      <Button
                        key={a}
                        variant={a === "Approve" ? "default" : "outline"}
                        onClick={() => setAction(a)}
                      >
                        {a === "Approve" ? (
                          <Check />
                        ) : a === "Decline" ? (
                          <CircleX />
                        ) : (
                          <MessageCircleQuestion />
                        )}
                        {a}
                      </Button>
                    ))}
                  </div>
                ) : (
                  <form
                    className="grid gap-4"
                    onSubmit={(e) => {
                      e.preventDefault();
                      const note = String(
                        new FormData(e.currentTarget).get("note") ?? "",
                      ).trim();
                      const status = outcomes[action];
                      setRows(
                        rows.map((c) =>
                          c.domain === selected.domain
                            ? { ...c, status, note }
                            : c,
                        ),
                      );
                      setNotice(
                        `${selected.name} · ${status}. Preview changes reset on refresh.`,
                      );
                      setSelected(null);
                    }}
                  >
                    {action === "Approve" ? (
                      <p className="text-sm">
                        Preview creating this workspace with {selected.contact}{" "}
                        as its first campus admin?
                      </p>
                    ) : (
                      <>
                        <Label htmlFor="note">
                          {action === "Decline"
                            ? "Reason for declining"
                            : "Question for the representative"}
                        </Label>
                        <Textarea
                          id="note"
                          name="note"
                          required
                          maxLength={1000}
                          onChange={(e) =>
                            e.target.setCustomValidity(
                              e.target.value.trim() ? "" : "Enter a message",
                            )
                          }
                        />
                      </>
                    )}
                    <div className="flex gap-2 justify-end">
                      <Button
                        type="button"
                        variant="outline"
                        onClick={() => setAction(null)}
                      >
                        Back
                      </Button>
                      <Button type="submit">{action}</Button>
                    </div>
                  </form>
                ))}
            </>
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
