"use client";
import { useForm } from "@tanstack/react-form";
import { useMutation } from "@tanstack/react-query";
import { REGEXP_ONLY_DIGITS } from "input-otp";
import { ArrowRight, LoaderCircle, MailCheck, ShieldCheck } from "lucide-react";
import { useEffect, useRef, useState } from "react";

import { requestCode, verify } from "@/api/generated/platform";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldLabel, FieldSet } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import {
  InputOTP,
  InputOTPGroup,
  InputOTPSlot,
} from "@/components/ui/input-otp";
import { codeSchema, emailSchema, signInError } from "./sign-in-validation";

type Step = { name: "email"; email: string } | { name: "code"; email: string };

export default function SignInForm() {
  const [step, setStep] = useState<Step>({ name: "email", email: "" });

  if (step.name === "email") {
    return (
      <EmailForm
        initialEmail={step.email}
        onSent={(email) => setStep({ name: "code", email })}
      />
    );
  }

  // Switching forms discards the code but keeps the address available for editing.
  return (
    <CodeForm
      email={step.email}
      onChangeEmail={() => setStep({ name: "email", email: step.email })}
    />
  );
}

function EmailForm({
  initialEmail,
  onSent,
}: {
  initialEmail: string;
  onSent: (email: string) => void;
}) {
  const [error, setError] = useState("");
  const send = useMutation({ mutationFn: requestCodeForEmail });
  const form = useForm({
    defaultValues: { email: initialEmail },
    validators: { onSubmit: emailSchema },
    onSubmit: async ({ value }) => {
      if (send.isPending) return;
      const email = value.email.trim();
      setError("");
      try {
        await send.mutateAsync(email);
        onSent(email);
      } catch (error) {
        setError(signInError(error, "send"));
      }
    },
  });

  return (
    <form
      noValidate
      className="w-full max-w-sm"
      onSubmit={(event) => {
        event.preventDefault();
        void form.handleSubmit();
      }}
    >
      <div className="size-12 rounded-xl bg-secondary text-primary grid place-items-center">
        <ShieldCheck />
      </div>
      <h1 className="mt-6 text-3xl font-semibold tracking-tight">
        Sign in to CampusDesk
      </h1>
      <p className="text-muted-foreground mt-3 mb-7 text-sm leading-6 wrap-break-word">
        Enter your email and we’ll send you a six-digit verification code.
      </p>
      <FieldSet disabled={send.isPending} className="gap-3">
        <form.Field name="email">
          {(field) => {
            const invalid =
              field.state.meta.isTouched && !field.state.meta.isValid;
            return (
              <Field data-invalid={invalid}>
                <FieldLabel htmlFor={field.name}>Email address</FieldLabel>
                <Input
                  className="h-11"
                  type="email"
                  id={field.name}
                  name={field.name}
                  autoComplete="email"
                  maxLength={254}
                  placeholder="you@campus.edu"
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
        </form.Field>
        {error && <FieldError>{error}</FieldError>}
        <SubmitButton busy={send.isPending} label="Continue" />
      </FieldSet>
    </form>
  );
}

function requestCodeForEmail(email: string) {
  return requestCode({ email });
}

function CodeForm({
  email,
  onChangeEmail,
}: {
  email: string;
  onChangeEmail: () => void;
}) {
  const [error, setError] = useState("");
  const codeInput = useRef<HTMLInputElement>(null);
  const [resent, setResent] = useState(false);
  const resend = useMutation({ mutationFn: requestCodeForEmail });
  const check = useMutation({
    mutationFn: (code: string) => verify({ email, code }),
  });
  const busy = resend.isPending || check.isPending || check.isSuccess;

  // Focus after mounting the code step or completing a resend.
  useEffect(() => {
    if (!resend.isPending) codeInput.current?.focus();
  }, [resend.isPending]);

  const form = useForm({
    defaultValues: { code: "" },
    validators: { onSubmit: codeSchema },
    onSubmit: async ({ value }) => {
      if (busy) return;
      setError("");
      setResent(false);
      try {
        await check.mutateAsync(value.code);
        // Reload the same URL so SessionGate sees the new cookie and the original next parameter.
        window.location.reload();
      } catch (error) {
        setError(signInError(error, "verify"));
      }
    },
  });

  async function resendCode() {
    if (busy) return;
    setError("");
    setResent(false);
    try {
      await resend.mutateAsync(email);
      // Keep the student's input if the resend fails.
      form.reset();
      setResent(true);
    } catch (error) {
      setError(signInError(error, "send"));
    }
  }

  return (
    <form
      noValidate
      className="w-full max-w-sm"
      onSubmit={(event) => {
        event.preventDefault();
        void form.handleSubmit();
      }}
    >
      <div className="size-12 rounded-xl bg-secondary text-primary grid place-items-center">
        <MailCheck />
      </div>
      <h1 className="mt-6 text-3xl font-semibold tracking-tight">
        Check your email
      </h1>
      <p className="text-muted-foreground mt-3 mb-7 text-sm leading-6 wrap-break-word">
        Enter the six-digit code sent to {email}.
      </p>
      <FieldSet disabled={busy} className="gap-3">
        <form.Field name="code">
          {(field) => {
            const invalid =
              field.state.meta.isTouched && !field.state.meta.isValid;
            return (
              <Field data-invalid={invalid}>
                <FieldLabel htmlFor={field.name}>Verification code</FieldLabel>
                <InputOTP
                  ref={codeInput}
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
        </form.Field>
        {error && <FieldError>{error}</FieldError>}
        <SubmitButton busy={busy} label="Verify and sign in" />
        <div className="flex justify-between">
          <Button type="button" variant="link" onClick={onChangeEmail}>
            Change email
          </Button>
          <Button type="button" variant="link" onClick={resendCode}>
            Resend code
          </Button>
        </div>
      </FieldSet>
      <p
        aria-live="polite"
        className="text-muted-foreground text-center text-sm mt-4"
      >
        {resent ? "New code requested. " : ""}Use the latest code within 10
        minutes.
      </p>
    </form>
  );
}

function SubmitButton({ busy, label }: { busy: boolean; label: string }) {
  return (
    <Button type="submit" className="mt-2 h-11">
      {busy ? (
        <>
          <LoaderCircle className="animate-spin" />
          Please wait
        </>
      ) : (
        <>
          {label}
          <ArrowRight />
        </>
      )}
    </Button>
  );
}
