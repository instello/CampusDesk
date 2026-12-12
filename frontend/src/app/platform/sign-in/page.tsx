"use client";
import { ArrowRight, LoaderCircle, MailCheck, ShieldCheck } from "lucide-react";
import Image from "next/image";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { signIn } from "../preview";

export default function SignIn() {
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [otp, setOtp] = useState("");
  const [expires, setExpires] = useState(0);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [limits, setLimits] = useState({ until: 0, sends: 0, attempts: 0 });
  async function submit(resend = false) {
    if (busy) return;
    setError("");
    const now = Date.now();
    const windowLimits =
      now >= limits.until
        ? { until: now + 600000, sends: 0, attempts: 0 }
        : limits;
    const sending = !otp || resend;
    if (sending ? windowLimits.sends >= 3 : windowLimits.attempts >= 5) {
      setError(
        "Too many attempts. Try again after " +
          new Date(windowLimits.until).toLocaleTimeString() +
          ".",
      );
      return;
    }
    setBusy(true);
    await new Promise((resolve) => setTimeout(resolve, 450));
    setBusy(false);
    if (sending) {
      setLimits({ ...windowLimits, sends: windowLimits.sends + 1 });
      setExpires(now + 600000);
      setOtp(String(123456 + windowLimits.sends));
      setCode("");
    } else if (now >= expires) {
      setError("This code has expired. Request another code.");
    } else if (code !== otp) {
      setLimits({ ...windowLimits, attempts: windowLimits.attempts + 1 });
      setError("Incorrect code. Check the six digits and try again.");
    } else signIn(email.trim());
  }
  return (
    <main className="min-h-dvh grid lg:grid-cols-2 p-3">
      <section className="hidden lg:flex relative overflow-hidden rounded-3xl bg-linear-to-b from-primary/5 to-primary/20 flex-col px-[12%] pt-[12%] pb-[55%]">
        <Image
          src="/campusdesk-logo.png"
          width={210}
          height={70}
          alt="CampusDesk"
          className="mix-blend-multiply -ml-3"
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
          className="absolute bottom-0 left-0 w-full"
        />
      </section>
      <div className="grid place-items-center p-5">
        <form
          className="w-full max-w-sm"
          onSubmit={(e) => {
            e.preventDefault();
            submit();
          }}
        >
          <Image
            src="/campusdesk-logo.png"
            width={180}
            height={60}
            alt="CampusDesk"
            className="lg:hidden mb-10 -ml-2"
          />
          <div className="size-12 rounded-xl bg-secondary text-primary grid place-items-center">
            {otp ? <MailCheck /> : <ShieldCheck />}
          </div>
          <h2 className="mt-6 text-3xl font-semibold tracking-tight">
            {otp ? "Check your email" : "Platform admin sign-in"}
          </h2>
          <p className="text-muted-foreground mt-3 mb-7 text-sm leading-6 break-words">
            {otp
              ? `If ${email} has platform access, it will receive a six-digit sign-in code.`
              : "Enter your admin email to receive a one-time sign-in code."}
          </p>
          <fieldset disabled={busy} className="grid gap-3">
            {otp ? (
              <>
                <Label htmlFor="code">Verification code</Label>
                <Input
                  className="h-12 text-center tracking-[.6em] md:text-lg"
                  id="code"
                  required
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  pattern="[0-9]{6}"
                  maxLength={6}
                  value={code}
                  onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))}
                />
              </>
            ) : (
              <>
                <Label htmlFor="email">Work email</Label>
                <Input
                  className="h-11"
                  required
                  id="email"
                  type="email"
                  autoComplete="email"
                  maxLength={254}
                  placeholder="admin@example.edu"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                />
              </>
            )}
            {error && (
              <p role="alert" className="text-sm font-medium">
                {error}
              </p>
            )}
            <Button type="submit" className="mt-2 h-11">
              {busy ? (
                <>
                  <LoaderCircle className="animate-spin" />
                  Please wait
                </>
              ) : (
                <>
                  {otp ? "Verify and sign in" : "Send sign-in code"}
                  <ArrowRight />
                </>
              )}
            </Button>
            {otp && (
              <div className="flex justify-between">
                <Button
                  type="button"
                  variant="link"
                  onClick={() => {
                    setOtp("");
                    setError("");
                    setLimits({ until: 0, sends: 0, attempts: 0 });
                  }}
                >
                  Change email
                </Button>
                <Button
                  type="button"
                  variant="link"
                  onClick={() => submit(true)}
                >
                  Resend code
                </Button>
              </div>
            )}
          </fieldset>
          <p
            aria-live="polite"
            className="mt-5 text-sm text-secondary-foreground bg-secondary rounded-lg p-3 text-center"
          >
            {otp
              ? `Preview code · ${otp}`
              : "Preview mode · No email will be sent"}
          </p>
        </form>
      </div>
    </main>
  );
}
