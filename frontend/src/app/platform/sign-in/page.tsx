import Image from "next/image";
import { type ReactNode, Suspense } from "react";
import SignInForm from "@/components/email-sign-in";
import { ThemeToggle } from "@/components/theme-toggle";
import { checkPlatformAccess } from "../auth";
import { SessionRefresh } from "../session-refresh";

async function SessionForm() {
  const access = await checkPlatformAccess("sign-in");
  if (access.state === "error") return access.fallback;
  return (
    <>
      <SessionRefresh />
      <SignInForm />
    </>
  );
}

async function SignInShell({ children }: { children: ReactNode }) {
  "use cache";

  return (
    <div className="min-h-dvh grid lg:grid-cols-2 p-3">
      <section className="hidden lg:flex relative overflow-hidden rounded-3xl bg-linear-to-b from-primary/5 to-primary/20 flex-col px-[12%] pt-[12%] pb-[55%]">
        <Image
          src="/campusdesk-logo.png"
          width={210}
          height={70}
          alt="CampusDesk"
          className="brand-logo -ml-3"
        />
        <h1 className="mt-16 text-5xl font-semibold tracking-tight leading-tight">
          Platform console
        </h1>
        <p className="text-lg mt-4 max-w-sm text-muted-foreground">
          Review workspace requests and manage campuses across CampusDesk.
        </p>
        <Image
          src="/campus.svg"
          width={540}
          height={210}
          alt=""
          className="campus-art absolute bottom-0 left-0 w-full"
        />
      </section>
      <div className="relative grid place-items-center px-5 py-14">
        <div className="absolute top-1 right-1 sm:top-4 sm:right-4">
          <ThemeToggle />
        </div>
        <div className="w-full max-w-sm">
          <Image
            src="/campusdesk-logo.png"
            width={180}
            height={60}
            alt="CampusDesk"
            className="brand-logo lg:hidden mb-10 -ml-2"
          />
          {children}
        </div>
      </div>
    </div>
  );
}

export default function SignIn() {
  return (
    <SignInShell>
      <Suspense
        fallback={
          <p aria-live="polite" className="text-muted-foreground">
            Checking your session…
          </p>
        }
      >
        <SessionForm />
      </Suspense>
    </SignInShell>
  );
}
