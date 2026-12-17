"use client";
import {
  ArrowDownWideNarrow,
  BookOpen,
  Building2,
  ChevronRight,
  CircleCheck,
  CircleDot,
  CircleHelp,
  Clock3,
  GraduationCap,
  IdCard,
  Plus,
  Search,
  Wifi,
} from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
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
import { NativeSelect } from "@/components/ui/native-select";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Textarea } from "@/components/ui/textarea";

const categories = {
  "IT Support": Wifi,
  Facilities: Building2,
  Academics: GraduationCap,
  Library: BookOpen,
  Administration: IdCard,
};
const statuses = {
  Open: { icon: CircleDot, style: "bg-muted text-foreground" },
  "In progress": {
    icon: Clock3,
    style: "bg-secondary text-secondary-foreground",
  },
  Resolved: {
    icon: CircleCheck,
    style: "border-primary/30 text-secondary-foreground bg-background",
  },
};
type Ticket = {
  id: number;
  title: string;
  category: keyof typeof categories;
  status: keyof typeof statuses;
  time: string;
  description: string;
};
const sample: Ticket[] = [
  {
    id: 1048,
    title: "Wi-Fi keeps disconnecting in Block B",
    category: "IT Support",
    status: "In progress",
    time: "12 min ago",
    description:
      "The campus Wi-Fi drops every few minutes in the second floor study area.",
  },
  {
    id: 1047,
    title: "Projector not working in Room 204",
    category: "Facilities",
    status: "Open",
    time: "2 hr ago",
    description:
      "The projector powers on but the screen stays blank during lectures.",
  },
  {
    id: 1042,
    title: "Unable to download semester transcript",
    category: "Academics",
    status: "Open",
    time: "Yesterday",
    description:
      "The download button is missing from the results page for semester four.",
  },
  {
    id: 1039,
    title: "Library book renewal request",
    category: "Library",
    status: "Resolved",
    time: "2 days ago",
    description:
      "Please extend my loan for Introduction to Algorithms by one week.",
  },
  {
    id: 1035,
    title: "Replacement student ID card",
    category: "Administration",
    status: "Resolved",
    time: "4 days ago",
    description: "I lost my ID card near the cafeteria and need a replacement.",
  },
];
function Status({ status }: { status: Ticket["status"] }) {
  const { icon: Icon, style } = statuses[status];
  return (
    <Badge className={`rounded-full px-2.5 py-1 gap-1.5 ${style}`}>
      <Icon />
      {status}
    </Badge>
  );
}
export default function Home() {
  const [tickets, setTickets] = useState(sample);
  const [filter, setFilter] = useState("All");
  const [query, setQuery] = useState("");
  const [oldest, setOldest] = useState(false);
  const [modal, setModal] = useState<"help" | "new" | Ticket | null>(null);
  const visible = tickets.filter(
    (t) =>
      (filter === "All" || t.status === filter) &&
      [`#CD-${t.id}`, t.category, t.title].some((value) =>
        value.toLowerCase().includes(query.trim().toLowerCase()),
      ),
  );
  if (oldest) visible.reverse();
  const wrap = "mx-auto w-[92%] max-w-6xl";
  return (
    <>
      <header className="border-b">
        <div className={`${wrap} flex items-center h-18 gap-1 sm:gap-4`}>
          <Image
            src="/campusdesk-logo.png"
            alt="CampusDesk"
            width={192}
            height={64}
            className="-ml-2 w-36 sm:w-48 brand-logo"
          />
          <Link
            href="/setup"
            className="ml-auto hidden md:flex items-center gap-2 text-sm font-medium text-primary hover:underline"
          >
            <Building2 className="size-4" />
            Set up your campus
          </Link>
          <div className="max-md:ml-auto">
            <ThemeToggle />
          </div>
          <Button
            variant="ghost"
            className="text-muted-foreground"
            aria-label="Help"
            onClick={() => setModal("help")}
          >
            <CircleHelp className="size-5" />
            <span className="hidden sm:inline">Help</span>
          </Button>
          <div className="flex gap-3 items-center border-l pl-2 sm:pl-5">
            <span className="rounded-full bg-secondary text-secondary-foreground font-semibold text-sm size-10 grid place-items-center">
              AR
            </span>
            <div className="hidden sm:block text-sm font-semibold">
              Aarav Rao
              <p className="font-normal text-muted-foreground text-xs">
                Student
              </p>
            </div>
          </div>
        </div>
      </header>
      <main className={`${wrap} py-7 sm:py-9`}>
        <Link
          href="/setup"
          className="mb-5 flex items-center justify-center gap-2 text-sm font-medium text-primary md:hidden"
        >
          <Building2 className="size-4" />
          Set up your campus
          <ChevronRight className="size-4" />
        </Link>
        <section className="relative overflow-hidden rounded-2xl bg-linear-to-r from-primary/6 to-primary/14 p-6 sm:p-9">
          <Image
            src="/campus.svg"
            alt=""
            width={540}
            height={210}
            className="campus-art absolute bottom-0 right-0 hidden md:block w-[47%]"
          />
          <h1 className="text-3xl sm:text-4xl font-semibold tracking-tight">
            Welcome back, Aarav!
          </h1>
          <p className="mt-2 text-muted-foreground">
            Need help with something on campus?
          </p>
          <Button
            className="mt-6 h-10 px-4 gap-2"
            onClick={() => setModal("new")}
          >
            <Plus className="size-5" />
            New ticket
          </Button>
        </section>
        <div className="flex flex-wrap gap-3 mt-9 mb-4 items-center">
          <h2 className="text-2xl font-semibold tracking-tight mr-auto max-sm:w-full">
            My tickets
          </h2>
          <div className="relative max-sm:flex-1">
            <Search className="absolute left-3 top-2.5 size-4 text-muted-foreground" />
            <Input
              type="search"
              aria-label="Search tickets"
              placeholder="Search tickets..."
              className="pl-9 h-9 sm:w-64"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>
          <Button
            variant="outline"
            className="h-9 gap-2 px-3"
            onClick={() => setOldest(!oldest)}
          >
            <ArrowDownWideNarrow />
            {oldest ? "Oldest first" : "Newest first"}
          </Button>
        </div>
        <Tabs
          value={filter}
          onValueChange={(v) => setFilter(String(v))}
          className="gap-0"
        >
          <div className="overflow-x-auto border-b">
            <TabsList
              variant="line"
              className="group-data-horizontal/tabs:h-12 p-0 gap-4 sm:gap-7"
            >
              {["All", ...Object.keys(statuses)].map((s) => (
                <TabsTrigger
                  key={s}
                  value={s}
                  className="px-1 gap-2 data-active:text-primary after:bg-primary group-data-horizontal/tabs:after:bottom-0"
                >
                  {s}
                  <span
                    className={`px-1.5 rounded-md text-xs leading-5 ${filter === s ? "bg-secondary" : "bg-muted"}`}
                  >
                    {
                      tickets.filter((t) => s === "All" || t.status === s)
                        .length
                    }
                  </span>
                </TabsTrigger>
              ))}
            </TabsList>
          </div>
          <TabsContent value={filter}>
            {visible.map((t) => {
              const Icon = categories[t.category];
              return (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => setModal(t)}
                  className="w-full text-left flex items-center gap-3 sm:gap-5 py-5 sm:px-2 border-b hover:bg-muted/60 transition-colors"
                >
                  <span className="hidden sm:grid place-items-center rounded-xl bg-primary/8 text-primary size-11 shrink-0">
                    <Icon size={22} />
                  </span>
                  <span className="flex-1 min-w-0">
                    <span className="block font-semibold text-base break-words">
                      {t.title}
                    </span>
                    <span className="block text-muted-foreground mt-1">
                      #CD-{t.id} · {t.category}
                      <span className="sm:hidden"> · {t.time}</span>
                    </span>
                  </span>
                  <span className="sm:w-32">
                    <Status status={t.status} />
                  </span>
                  <span className="hidden sm:block w-26 text-muted-foreground text-right">
                    {t.time}
                  </span>
                  <ChevronRight className="hidden sm:block size-4 text-muted-foreground" />
                </button>
              );
            })}
            {!visible.length && (
              <p className="py-12 text-center text-muted-foreground">
                No matching tickets. Try another search or status.
              </p>
            )}
          </TabsContent>
        </Tabs>
      </main>
      <Dialog
        open={!!modal}
        onOpenChange={(open) => {
          if (!open) setModal(null);
        }}
      >
        <DialogContent className="p-6">
          {modal === "help" ? (
            <>
              <DialogTitle>Using CampusDesk</DialogTitle>
              <DialogDescription>
                Choose New ticket to describe an issue. Select a ticket to view
                its details, or search by title, category or ticket number. This
                preview uses sample data. Refreshing clears your changes.
              </DialogDescription>
            </>
          ) : modal === "new" ? (
            <>
              <DialogTitle>New ticket</DialogTitle>
              <DialogDescription>
                Describe your issue for campus support. This preview saves
                tickets until you refresh.
              </DialogDescription>
              <form
                className="grid gap-4"
                onSubmit={(e) => {
                  e.preventDefault();
                  const data = new FormData(e.currentTarget);
                  const ticket: Ticket = {
                    id: tickets[0].id + 1,
                    title: String(data.get("title")).trim(),
                    category: data.get("category") as Ticket["category"],
                    description: String(data.get("description")).trim(),
                    status: "Open",
                    time: "Just now",
                  };
                  setTickets([ticket, ...tickets]);
                  setFilter("All");
                  setQuery("");
                  setOldest(false);
                  setModal(ticket);
                }}
              >
                <Label htmlFor="title">Title</Label>
                <Input
                  required
                  pattern=".*\S.*"
                  maxLength={120}
                  name="title"
                  id="title"
                />
                <Label htmlFor="category">Category</Label>
                <NativeSelect
                  required
                  name="category"
                  id="category"
                  className="w-full"
                >
                  <option value="">Select a category</option>
                  {Object.keys(categories).map((c) => (
                    <option key={c}>{c}</option>
                  ))}
                </NativeSelect>
                <Label htmlFor="description">Description</Label>
                <Textarea
                  required
                  id="description"
                  name="description"
                  maxLength={2000}
                  onChange={(e) =>
                    e.target.setCustomValidity(
                      e.target.value.trim() ? "" : "Enter a description",
                    )
                  }
                />
                <Button type="submit">Create ticket</Button>
              </form>
            </>
          ) : (
            modal && (
              <>
                <DialogTitle className="pr-6 break-words">
                  {modal.title}
                </DialogTitle>
                <DialogDescription>
                  #CD-{modal.id} · {modal.category} · {modal.time}
                </DialogDescription>
                <Status status={modal.status} />
                <p className="whitespace-pre-wrap break-words text-sm max-h-60 overflow-auto">
                  {modal.description}
                </p>
              </>
            )
          )}
        </DialogContent>
      </Dialog>
    </>
  );
}
