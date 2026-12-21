[Course guide](README.md) · Beginner 2 · Session 1

# Create and use components

**How can one button display both Continue and Verify and sign in?** A component can keep its appearance while the parent supplies different values.

## 2.1–2.2 Function components and JSX

[Source · `src/components/email-sign-in.tsx` · lines 272–288](../../src/components/email-sign-in.tsx#L272-L288)

```tsx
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
```

Read the first line as “receive a busy flag and a label”. When busy is true, React renders a spinner and Please wait. Otherwise it renders the label and an arrow. The empty paired tags group siblings without adding a wrapper to the page.

## 2.3 Props pass values and callbacks

[Source · `src/components/email-sign-in.tsx` · lines 120–122](../../src/components/email-sign-in.tsx#L120-L122)

```tsx
        {error && <FieldError>{error}</FieldError>}
        <SubmitButton busy={send.isPending} label="Continue" />
      </FieldSet>
```

The string is fixed for this call. The expression in braces reads the current request state. When that value changes, the parent can render SubmitButton again with new props.

[Source · `src/components/email-sign-in.tsx` · lines 24–31](../../src/components/email-sign-in.tsx#L24-L31)

```tsx
  if (step.name === "email") {
    return (
      <EmailForm
        initialEmail={step.email}
        onSent={(email) => setStep({ name: "code", email })}
      />
    );
  }
```

Here onSent is itself a function. EmailForm calls it with the address after the request succeeds. SignInForm owns the decision to display the code screen. The child reports what happened through the callback.

## 2.4–2.5 Compose, import and export

[Source · `src/app/sign-in/page.tsx` · lines 1–9](../../src/app/sign-in/page.tsx#L1-L9)

```tsx
import AccountEntry from "@/components/account-entry";
export const metadata = { title: "Sign in | CampusDesk" };
export default function Page({
  searchParams,
}: {
  searchParams: Promise<{ next?: string | string[] }>;
}) {
  return <AccountEntry page="/sign-in" searchParams={searchParams} />;
}
```

The page imports a default export and supplies two props. Follow AccountEntry to the session check, then SignInForm, EmailForm and SubmitButton. A named export instead uses braces on import, as in the shared theme control.

[Source · `src/app/page.tsx` · lines 4–4](../../src/app/page.tsx#L4-L4)

```tsx
import { ThemeToggle } from "@/components/theme-toggle";
```

Open [ThemeToggle](../../src/components/theme-toggle.tsx) to find its matching export. The @ alias points to src through [tsconfig.json](../../tsconfig.json).

## Try it yourself

Find both SubmitButton calls in the email sign-in file. List the values passed for busy and label. Then predict the button text while a resend is pending.

<details>
<summary>Trainer notes and expected result</summary>

Show the email screen first. Continue uses send.isPending. Verify and sign in uses busy, which includes resend, verification and successful verification before reload. A resend therefore also displays Please wait. Ask which single function to edit to change both spinners.

</details>

Previous · [Introduction to React](beginner-01-react.md) | Next · [Styling with Tailwind CSS](beginner-03-tailwind.md)
