[Course guide](README.md) · Beginner 7 · Session 5

# Introduction to TypeScript

**Why can the verification code start with zero?** A type tells the editor what values a function expects before the program runs.

## 7.1–7.2 Basic types, arrays and objects

[Source · `src/components/students.tsx` · lines 42–48](../../src/components/students.tsx#L42-L48)

```tsx
const size = 10;

export function Students({ campus }: { campus: string }) {
  const client = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<ListStudentsStatus>();
  const [dialog, setDialog] = useState<"add" | StudentView>();
```

The page size and page number are numbers. The campus slug is a string. A pending flag such as [the one in Students](../../src/components/students.tsx#L57) is a boolean. A pair of braces describes an object with named properties.

[Source · `src/api/generated/models/ticketPage.ts` · lines 9–13](../../src/api/generated/models/ticketPage.ts#L9-L13)

```ts
export interface TicketPage {
  items: TicketItem[];
  /** @nullable */
  nextCursor: string | null;
}
```

The items property holds an array of TicketItem objects. nextCursor can hold text or null. Null means there is no further page.

## 7.3–7.5 Functions, interfaces, types and props

[Source · `src/components/email-sign-in.tsx` · lines 42–48](../../src/components/email-sign-in.tsx#L42-L48)

```tsx
function EmailForm({
  initialEmail,
  onSent,
}: {
  initialEmail: string;
  onSent: (email: string) => void;
}) {
```

EmailForm receives an object and extracts two props. initialEmail is text. onSent accepts a string and its caller expects no return value, written void. An interface such as TicketPage names an object shape. A type alias can also name a union of alternatives.

## 7.6–7.7 State and inference

[Source · `src/components/email-sign-in.tsx` · lines 138–145](../../src/components/email-sign-in.tsx#L138-L145)

```tsx
  const [error, setError] = useState("");
  const codeInput = useRef<HTMLInputElement>(null);
  const [resent, setResent] = useState(false);
  const resend = useMutation({ mutationFn: requestCodeForEmail });
  const check = useMutation({
    mutationFn: (code: string) => verify({ email, code }),
  });
  const busy = resend.isPending || check.isPending || check.isSuccess;
```

TypeScript infers a string from the empty quotes and a boolean from false. For a state variable that starts empty but will hold a student object or the word add, the explicit type in Students gives the compiler more information.

[Source · `tests/sign-in-validation.test.ts` · lines 16–21](../../tests/sign-in-validation.test.ts#L16-L21)

```ts
test("a code is exactly six digits, including any leading zeros", () => {
  expect(codeSchema.parse({ code: "001234" }).code).toBe("001234");
  for (const code of ["", "12345", "1234567", "12345a", 123456]) {
    expect(codeSchema.safeParse({ code }).success).toBe(false);
  }
});
```

The browser receives text. A number would discard leading zeros. Zod checks the value at runtime even when it comes from outside TypeScript.

## Try it yourself

Predict which test inputs fail. Run `bun test tests/sign-in-validation.test.ts`. In a disposable edit change setResent(true) to pass a string, run `bunx tsc --noEmit`, then restore the original line.

<details>
<summary>Trainer notes and expected result</summary>

The six-character string beginning with zeros passes. A number and every malformed string in the loop fail. The setter expects a boolean, so the edited call fails type checking. Ask students to explain the difference between a compile-time diagnostic and a rejected user input.

</details>

Previous · [API calls, promises and Orval](beginner-06-api.md) | Next · [Next.js App Router](pro-01-nextjs.md)
