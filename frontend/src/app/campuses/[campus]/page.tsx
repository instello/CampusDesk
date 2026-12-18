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

export const metadata = { title: "Campus workspace | CampusDesk" };
type Props = { params: Promise<{ campus: string }> };
async function Workspace({ params }: Props) {
  const { campus } = await params;
  if (!/^[a-z0-9-]+$/.test(campus)) notFound();
  try {
    const member = await openWorkspace(campus);
    return (
      <div className="space-y-5 wrap-anywhere">
        <span className="rounded-full text-sm font-medium bg-secondary text-secondary-foreground px-3 py-1">
          {member.role === "CAMPUS_ADMIN"
            ? "Campus Admin"
            : member.role === "STUDENT"
              ? "Student"
              : "Staff"}
        </span>
        <h1 className="text-3xl font-semibold">{member.name}</h1>
        <p>{member.location}</p>
        <p className="text-sm text-muted-foreground">
          Signed in as {member.email}
        </p>
        <AccountMenu email={member.email ?? ""} />
        {member.role === "CAMPUS_ADMIN" && (
          <Students key={campus} campus={campus} />
        )}
      </div>
    );
  } catch (error) {
    if (error instanceof ApiError && error.status === 401)
      redirect(signInUrl(`/campuses/${campus}`));
    if (error instanceof ApiError && error.status === 403)
      return (
        <div className="space-y-5">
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
      <p role="alert">
        Unable to load this campus. Please reload the page to try again.
      </p>
    );
  }
}
export default function Page({ params }: Props) {
  return (
    <main className="min-h-dvh px-4 pt-16 pb-6 bg-muted/50 grid place-items-center">
      <div className="absolute top-5 right-5">
        <ThemeToggle />
      </div>
      <div className="max-w-lg has-[section]:max-w-3xl w-full rounded-3xl bg-card shadow-sm border overflow-hidden">
        <div className="p-7 sm:p-14">
          <Link href="/">
            <Image
              src="/campusdesk-logo.png"
              alt="CampusDesk"
              width={180}
              height={60}
              className="brand-logo -ml-2 mb-8"
            />
          </Link>
          <Suspense fallback={<p>Checking your membership…</p>}>
            <Workspace params={params} />
          </Suspense>
        </div>
        <Image
          alt=""
          src="/campus.svg"
          width={540}
          height={210}
          className="campus-art w-full"
        />
      </div>
    </main>
  );
}
