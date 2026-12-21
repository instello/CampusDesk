[Course guide](README.md) · Beginner 5 · Session 3

# React hooks

**Which values should React remember?** Follow the address from the first screen to the code screen and back.

## 5.1 useState remembers a value between renders

[Source · `src/components/email-sign-in.tsx` · lines 19–40](../../src/components/email-sign-in.tsx#L19-L40)

```tsx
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
```

The initial step shows an empty address. Calling setStep schedules a new render. Both steps keep the email in the parent. The digits live inside CodeForm, so leaving that form discards them.

## 5.2 useEffect synchronizes with something outside React

[Source · `src/components/use-ticket-events.ts` · lines 13–20](../../src/components/use-ticket-events.ts#L13-L20)

```ts
  useEffect(() => {
    if (typeof EventSource === "undefined") return;
    const stream = new EventSource(`${getListTicketsUrl(campus)}/events`);
    // Also catch changes between the initial read and subscription or reconnect.
    stream.onopen = refresh;
    stream.onmessage = refresh;
    return () => stream.close();
  }, [campus, refresh]);
```

EventSource opens a stream from Spring. An open or message event asks React Query to refresh this campus's data. Cleanup closes the old connection when the dependencies change or the component leaves. The dependency array tells React when the work needs to run again.

## 5.3 Focus the OTP input with useRef

[Source · `src/components/email-sign-in.tsx` · lines 138–150](../../src/components/email-sign-in.tsx#L138-L150)

```tsx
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
```

The [OTP input](../../src/components/email-sign-in.tsx#L209-L211) receives this ref. React sets current to the input element after mounting. The effect focuses it on entry and when a resend finishes. The form still owns the visible digits. Changing a ref alone does not trigger rendering.

**Try it** — After Continue, type a digit without clicking a slot. Resend the code and check where keyboard input goes once the request finishes.

## 5.4 useContext reads shared information

[Source · `src/components/ui/input-otp.tsx` · lines 49–50](../../src/components/ui/input-otp.tsx#L49-L50)

```tsx
  const inputOTPContext = React.useContext(OTPInputContext);
  const { char, hasFakeCaret, isActive } = inputOTPContext?.slots[index] ?? {};
```

Each slot reads the shared OTP context using its own index. The first slot can show a different character from the second without receiving all six characters individually as props.

## 5.5 Custom hooks group reusable behavior

[Source · `src/components/theme-toggle.tsx` · lines 14–15](../../src/components/theme-toggle.tsx#L14-L15)

```tsx
export function ThemeToggle() {
  const { theme, setTheme } = useTheme();
```

The next-themes library supplies useTheme. The component gets both the current theme and a function to change it. Hook calls belong at the top level of a component or custom hook. The [useTicketEvents hook](../../src/components/use-ticket-events.ts) owns the effect above and returns the refresh function used after a successful ticket change.

## Try it yourself

While signed out, request a code with a local test account, enter two digits and choose Change email. Predict what remains. Without the backend, trace the two setStep calls and identify which component owns each value.

<details>
<summary>Trainer notes and expected result</summary>

The address is retained and the digits are discarded. Ask students to identify the setter that caused the render. Then contrast saved state with the event stream, whose connection needs cleanup.

</details>

Previous · [Routing and navigation](beginner-04-routing.md) | Next · [API calls, promises and Orval](beginner-06-api.md)
