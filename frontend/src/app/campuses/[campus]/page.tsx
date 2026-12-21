import {
  BriefcaseBusiness,
  GraduationCap,
  MapPin,
  ShieldCheck,
} from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { notFound, redirect } from "next/navigation";
import { Suspense } from "react";
import { signInUrl } from "@/account-routing";
import { openWorkspace } from "@/api/generated/server";
import { ApiError } from "@/api/request";
import { AccountMenu } from "@/components/account-menu";
import SignOut from "@/components/sign-out";
import { Students } from "@/components/students";
import { ThemeToggle } from "@/components/theme-toggle";
import { Tickets } from "@/components/tickets";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";

export const metadata = { title: "Campus workspace | CampusDesk" };
type Props = { params: Promise<{ campus: string }> };
async function Workspace({ params }: Props) {
  const { campus } = await params;
  if (!/^[a-z0-9-]+$/.test(campus)) notFound();
  try {
    const member = await openWorkspace(campus);
    const admin = member.role === "CAMPUS_ADMIN";
    const RoleIcon = admin
      ? ShieldCheck
      : member.role === "STUDENT"
        ? GraduationCap
        : BriefcaseBusiness;
    return (
      <>
        <header className="border-b bg-card">
          <div className="mx-auto flex h-16 max-w-6xl items-center gap-2 px-4 sm:px-8">
            <Link href="/" className="-ml-1 mr-auto">
              <Image
                src="/campusdesk-logo.png"
                alt="CampusDesk"
                width={150}
                height={50}
                className="brand-logo w-32 sm:w-[150px]"
              />
            </Link>
            <ThemeToggle />
            <span className="mx-1 h-6 border-l" />
            <AccountMenu email={member.email ?? ""} />
          </div>
        </header>
        <main className="mx-auto max-w-6xl space-y-8 px-4 py-6 sm:px-8 sm:py-9">
          <div className="relative isolate overflow-hidden rounded-2xl border border-primary/15 bg-linear-to-r from-secondary/60 to-secondary px-5 py-6 sm:px-8 sm:py-8 md:pr-[34%]">
            <div className="flex items-center gap-1.5 text-sm font-medium text-secondary-foreground">
              <RoleIcon className="size-4" />
              {admin
                ? "Campus Admin"
                : member.role === "STUDENT"
                  ? "Student"
                  : "Staff"}
            </div>
            <h1 className="mt-2 text-2xl font-semibold tracking-tight sm:text-3xl">
              {member.name}
            </h1>
            <p className="mt-2 flex items-center gap-1.5 text-sm text-muted-foreground">
              <MapPin className="size-4 shrink-0" />
              {member.location}
            </p>
            <Image
              src="/campus.svg"
              alt=""
              width={540}
              height={210}
              className="campus-art absolute right-0 bottom-0 -z-10 hidden w-1/3 mix-blend-multiply md:block"
            />
          </div>
          {admin ? (
            <Tabs key={campus} defaultValue="tickets" className="gap-6">
              <TabsList variant="line" aria-label="Campus management">
                <TabsTrigger value="tickets">Tickets</TabsTrigger>
                <TabsTrigger value="students">Students</TabsTrigger>
              </TabsList>
              <TabsContent value="tickets">
                <Tickets campus={campus} admin />
              </TabsContent>
              <TabsContent value="students">
                <Students campus={campus} />
              </TabsContent>
            </Tabs>
          ) : member.role === "STUDENT" ? (
            <Tickets key={campus} campus={campus} />
          ) : (
            <section className="rounded-xl border bg-card p-6">
              <h2 className="font-semibold">Your campus access</h2>
              <p className="mt-2 text-sm text-muted-foreground">
                Signed in as {member.email}
              </p>
              <p className="mt-1 text-sm text-muted-foreground">
                Contact your Campus Admin if your account details need to
                change.
              </p>
            </section>
          )}
        </main>
      </>
    );
  } catch (error) {
    if (error instanceof ApiError && error.status === 401)
      redirect(signInUrl(`/campuses/${campus}`));
    if (error instanceof ApiError && error.status === 403)
      return (
        <div className="mx-auto max-w-lg space-y-5 px-6 py-20">
          <h1 className="text-2xl font-semibold">No access to this campus</h1>
          <p>
            Use the email linked to this workspace. If you need student access,
            contact your Campus Admin.
          </p>
          <Link className="block text-primary" href="/workspaces">
            My workspaces
          </Link>
          <SignOut />
        </div>
      );
    return (
      <p className="p-8 text-center" role="alert">
        Unable to load this campus. Please reload the page to try again.
      </p>
    );
  }
}
export default function Page({ params }: Props) {
  return (
    <div className="min-h-dvh wrap-anywhere bg-muted/60">
      <Suspense
        fallback={
          <output className="block p-8 text-center">
            Checking your membership…
          </output>
        }
      >
        <Workspace params={params} />
      </Suspense>
    </div>
  );
}
