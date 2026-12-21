import { ArrowRight, Building2 } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { ThemeToggle } from "@/components/theme-toggle";

export const metadata = {
  title: "CampusDesk | Campus support",
  description:
    "Report campus issues, track progress and find help with CampusDesk.",
  robots: { index: true, follow: true },
};
export default function Home() {
  return (
    <div className="mx-auto max-w-7xl px-5 sm:px-10">
      <header className="flex items-center gap-4 h-20 sm:h-24">
        <Image
          src="/campusdesk-logo.png"
          alt="CampusDesk"
          width={192}
          height={64}
          className="brand-logo -ml-2 w-40 sm:w-48 mr-auto"
        />
        <ThemeToggle />
        <Link href="/sign-in" className="text-sm font-semibold hover:underline">
          Sign in
        </Link>
      </header>
      <main className="mb-6 rounded-[2rem] overflow-hidden bg-linear-to-b from-primary/5 to-primary/15 text-center">
        <div className="px-5 pt-14 sm:pt-20">
          <h1 className="text-5xl sm:text-7xl tracking-tight font-semibold text-balance">
            Campus support,
            <br />
            <span className="text-primary">simplified.</span>
          </h1>
          <p className="mx-auto mt-5 max-w-md text-muted-foreground leading-7 text-balance">
            Report a problem, follow a request, or help your campus resolve it.
          </p>
          <Link
            href="/sign-in"
            className="inline-flex items-center gap-3 mt-7 bg-primary text-primary-foreground rounded-xl py-3.5 px-6 font-medium hover:bg-primary/90"
          >
            Sign in to CampusDesk <ArrowRight className="size-4" />
          </Link>
          <div className="mt-8 flex flex-wrap justify-center gap-x-2 gap-y-1 text-sm">
            <span>Bringing CampusDesk to your institution?</span>
            <Link
              href="/setup"
              className="inline-flex items-center gap-1 text-primary font-semibold hover:underline"
            >
              <Building2 className="size-4" />
              Set up your campus
            </Link>
          </div>
        </div>
        <Image
          priority
          alt=""
          src="/campus.svg"
          width={540}
          height={210}
          className="campus-art w-full mx-auto max-w-3xl mt-8"
        />
      </main>
    </div>
  );
}
