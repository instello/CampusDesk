[Course guide](README.md) · Beginner 3 · Session 2

# Styling with Tailwind CSS

**Why does the same screen work on a phone and a laptop?** Tailwind builds CSS from small class names that describe individual styling decisions.

## 3.1 Installation and configuration

CampusDesk already declares Tailwind and its Turbopack integration in [package.json](../../package.json). Running `bun install` in frontend installs them. [The root layout](../../src/app/layout.tsx#L3) loads the global stylesheet.

[Source · `src/app/globals.css` · lines 1–5](../../src/app/globals.css#L1-L5)

```css
@import "tailwindcss";
@import "tw-animate-css";
@import "shadcn/tailwind.css";

@custom-variant dark (&:is(.dark *));
```

## 3.2 Theme customization

[Source · `src/app/globals.css` · lines 36–37](../../src/app/globals.css#L36-L37)

```css
  --color-primary-foreground: var(--primary-foreground);
  --color-primary: var(--primary);
```

These lines belong to the theme block. The primary token connects utilities such as text-primary to a CSS variable. Compare [the light value](../../src/app/globals.css#L54) and [the dark value](../../src/app/globals.css#L98). A token changes every consumer while a class on a single element changes just that use.

## 3.3–3.5 Utilities, responsive rules and layout

[Source · `src/components/account-entry.tsx` · lines 21–25](../../src/components/account-entry.tsx#L21-L25)

```tsx
    <main className="min-h-dvh grid place-items-center bg-linear-to-b from-secondary to-background px-4 py-16">
      <div className="absolute top-4 right-4">
        <ThemeToggle />
      </div>
      <div className="bg-card w-full max-w-md rounded-3xl shadow-sm border p-7 sm:p-10">
```

- The main element uses grid and place-items-center to center the card. min-h-dvh gives it at least the visible viewport height.
- w-full fills the available width and max-w-md caps it. The card uses p-7 by default and sm:p-10 from the small breakpoint upward.
- Flex is useful for arranging items in a row. Compare the home header and the student list below.

[Source · `src/app/page.tsx` · lines 14–15](../../src/app/page.tsx#L14-L15)

```tsx
    <div className="mx-auto max-w-7xl px-5 sm:px-10">
      <header className="flex items-center gap-4 h-20 sm:h-24">
```

[Source · `src/components/students.tsx` · lines 192–192](../../src/components/students.tsx#L192-L192)

```tsx
                  className="grid grid-cols-[1fr_auto] items-center gap-x-2 gap-y-1 px-4 py-4 text-sm hover:bg-muted/40 md:grid-cols-[1.4fr_1fr_1.6fr_6rem_6rem] md:gap-4 md:px-6"
```

The list starts with two columns. At md the row uses five columns with more space between them. At lg the [student initials](../../src/components/students.tsx#L197) become visible. Prefixes apply at that breakpoint and above unless another rule overrides them.

## Try it yourself

Open /sign-in while signed out. Resize the viewport, toggle the theme and inspect the card's computed padding. Then find the class that places space between the logo and the controls on the home page.

<details>
<summary>Trainer notes and expected result</summary>

Compare widths on either side of the small breakpoint. The card padding increases. The header uses gap-4 for regular spacing and mr-auto on the image to consume extra room. Ask why changing the primary token could affect more than the sign-in screen.

</details>

Previous · [Create and use components](beginner-02-components.md) | Next · [Routing and navigation](beginner-04-routing.md)
