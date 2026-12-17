"use client";
import { useForm } from "@tanstack/react-form";
import { useMutation } from "@tanstack/react-query";
import { REGEXP_ONLY_DIGITS } from "input-otp";
import { ArrowRight, LoaderCircle, MailCheck, ShieldCheck } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import {
  requestCampusCode,
  requestCode,
  requestMemberCode,
  verify,
  verifyCampusCode,
  verifyMemberCode,
} from "@/api/generated/platform";
import { ApiError, ApiErrorCode } from "@/api/request";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldLabel, FieldSet } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import {
  InputOTP,
  InputOTPGroup,
  InputOTPSlot,
} from "@/components/ui/input-otp";

const emailSchema = z.object({
  email: z
    .string()
    .trim()
    .pipe(z.email("Enter a valid work email address.").max(254)),
});
const codeSchema = z.object({
  code: z
    .string()
    .regex(/^\d{6}$/, "Enter all six digits of your verification code."),
});

const flows = {
  platform: {
    send: requestCode,
    check: verify,
    title: "Platform admin sign-in",
    intro: "Enter your admin email to receive a one-time sign-in code.",
  },
  setup: {
    send: requestCampusCode,
    check: verifyCampusCode,
    title: "Verify your work email",
    intro:
      "Use your official campus email to start a request or check one you’ve already submitted.",
  },
  member: {
    send: requestMemberCode,
    check: verifyMemberCode,
    title: "Sign in to your campus",
    intro:
      "Use the work email linked to your campus membership. For a new workspace, use the address you verified during setup.",
  },
};
export default function SignInForm({
  flow = "platform",
}: {
  flow?: keyof typeof flows;
}) {
  const config = flows[flow];
  const campus = flow === "setup";
  const [email, setEmail] = useState("");
  const otp = Boolean(email);
  const [error, setError] = useState("");
  const [resent, setResent] = useState(false);
  const send = useMutation({
    mutationFn: async (address: string) => {
      await config.send({ email: address });
    },
  });
  const check = useMutation({
    mutationFn: (code: string) => config.check({ email, code }),
  });
  const busy = send.isPending || check.isPending || check.isSuccess;

  const emailForm = useForm({
    defaultValues: { email: "" },
    validators: { onSubmit: emailSchema },
    onSubmit: async ({ value }) => sendCode(value.email.trim()),
  });
  const codeForm = useForm({
    defaultValues: { code: "" },
    validators: { onSubmit: codeSchema },
    onSubmit: async ({ value }) => {
      if (busy) return;
      setError("");
      setResent(false);
      try {
        await check.mutateAsync(value.code);
        if (flow === "member") window.location.reload();
        else window.location.replace(campus ? "/setup" : "/platform");
      } catch (err) {
        showError(err, true);
      }
    },
  });
  async function sendCode(address: string) {
    if (busy) return;
    setError("");
    setResent(false);
    try {
      await send.mutateAsync(address);
      codeForm.reset();
      setResent(otp);
      setEmail(address);
    } catch (err) {
      showError(err, false);
    }
  }
  function showError(err: unknown, verifying: boolean) {
    const problemCode = err instanceof ApiError ? err.code : undefined;
    if (problemCode === ApiErrorCode.TOO_MANY_REQUESTS)
      setError("Too many attempts. Please try again in 10 minutes.");
    else if (problemCode === ApiErrorCode.UNAUTHORIZED && verifying)
      setError("Invalid or expired code. Try again or request a new code.");
    else if (problemCode === ApiErrorCode.FORBIDDEN)
      setError("The request could not be verified. Please try again.");
    else if (
      problemCode === ApiErrorCode.VALIDATION_ERROR ||
      problemCode === ApiErrorCode.BAD_REQUEST
    )
      setError("Check your email address and verification code.");
    else setError("Unable to complete sign-in. Please try again.");
  }

  return (
    <form
      noValidate
      className="w-full max-w-sm"
      onSubmit={(e) => {
        e.preventDefault();
        void (otp ? codeForm : emailForm).handleSubmit();
      }}
    >
      <div className="size-12 rounded-xl bg-secondary text-primary grid place-items-center">
        {otp ? <MailCheck /> : <ShieldCheck />}
      </div>
      <h2 className="mt-6 text-3xl font-semibold tracking-tight">
        {otp ? "Check your email" : config.title}
      </h2>
      <p className="text-muted-foreground mt-3 mb-7 text-sm leading-6 wrap-break-word">
        {otp
          ? campus
            ? `Enter the six-digit code sent to ${email}.`
            : `If ${email} has access, it will receive a six-digit sign-in code.`
          : config.intro}
      </p>
      <FieldSet disabled={busy} className="gap-3">
        {otp ? (
          <codeForm.Field name="code">
            {(field) => {
              const invalid =
                field.state.meta.isTouched && !field.state.meta.isValid;
              return (
                <Field data-invalid={invalid}>
                  <FieldLabel htmlFor={field.name}>
                    Verification code
                  </FieldLabel>
                  <InputOTP
                    id={field.name}
                    name={field.name}
                    maxLength={6}
                    inputMode="numeric"
                    pattern={REGEXP_ONLY_DIGITS}
                    autoComplete="one-time-code"
                    disabled={busy}
                    value={field.state.value}
                    onChange={(value) => {
                      field.handleChange(value);
                      setError("");
                    }}
                    onBlur={field.handleBlur}
                    aria-invalid={invalid}
                    aria-describedby={invalid ? "code-error" : undefined}
                    containerClassName="w-full gap-2"
                  >
                    {[0, 3].map((start) => (
                      <InputOTPGroup key={start} className="flex-1 gap-1.5">
                        {[start, start + 1, start + 2].map((index) => (
                          <InputOTPSlot
                            key={index}
                            index={index}
                            className="h-13 flex-1 min-w-0 rounded-lg border text-xl font-semibold tabular-nums"
                          />
                        ))}
                      </InputOTPGroup>
                    ))}
                  </InputOTP>
                  {invalid && (
                    <FieldError
                      id="code-error"
                      errors={field.state.meta.errors}
                    />
                  )}
                </Field>
              );
            }}
          </codeForm.Field>
        ) : (
          <emailForm.Field name="email">
            {(field) => {
              const invalid =
                field.state.meta.isTouched && !field.state.meta.isValid;
              return (
                <Field data-invalid={invalid}>
                  <FieldLabel htmlFor={field.name}>Work email</FieldLabel>
                  <Input
                    className="h-11"
                    type="email"
                    id={field.name}
                    name={field.name}
                    autoComplete="email"
                    maxLength={254}
                    placeholder={
                      flow === "platform"
                        ? "admin@example.edu"
                        : "you@campus.edu"
                    }
                    value={field.state.value}
                    onChange={(e) => {
                      field.handleChange(e.target.value);
                      setError("");
                    }}
                    onBlur={field.handleBlur}
                    aria-invalid={invalid}
                    aria-describedby={invalid ? "email-error" : undefined}
                  />
                  {invalid && (
                    <FieldError
                      id="email-error"
                      errors={field.state.meta.errors}
                    />
                  )}
                </Field>
              );
            }}
          </emailForm.Field>
        )}
        {error && <FieldError>{error}</FieldError>}
        <Button type="submit" className="mt-2 h-11">
          {busy ? (
            <>
              <LoaderCircle className="animate-spin" />
              Please wait
            </>
          ) : (
            <>
              {otp
                ? campus
                  ? "Verify and continue"
                  : "Verify and sign in"
                : campus
                  ? "Send verification code"
                  : "Send sign-in code"}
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
                setEmail("");
                setError("");
                setResent(false);
                codeForm.reset();
              }}
            >
              Change email
            </Button>
            <Button
              type="button"
              variant="link"
              onClick={() => sendCode(email)}
            >
              Resend code
            </Button>
          </div>
        )}
      </FieldSet>
      {otp && (
        <p
          aria-live="polite"
          className="text-muted-foreground text-center text-sm mt-4"
        >
          {resent ? "New code requested. " : ""}Use the latest code within 10
          minutes.
        </p>
      )}
    </form>
  );
}
