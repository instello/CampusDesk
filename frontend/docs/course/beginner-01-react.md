[Course guide](README.md) · Beginner 1 · Session 1

# Introduction to React

**Can you find the code behind the Sign in link?** Open the local home page. Identify the logo, theme switcher and link before opening the editor.

## 1.1 A screen is a tree of components

React lets us describe a screen with functions called components. The Home function returns a tree of elements. Its header contains an image, a reusable theme control and a link.

[Source · `src/app/page.tsx` · lines 12–27](../../src/app/page.tsx#L12-L27)

```tsx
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
```

Read from the outside in. Lowercase names such as header become HTML elements. Capitalized names such as ThemeToggle refer to components. One component can contain several others.

## 1.2–1.3 Vite, App.jsx and the CampusDesk entry point

A basic Vite React project usually starts with an HTML root, a main.jsx file that mounts React and an App.jsx component. The [Vite setup guide](https://vite.dev/guide/) covers creating that scaffold. CampusDesk already runs on Next.js. Start with [the local setup guide](../../README.md#run-locally), run `bun install` and `bun dev` inside frontend, then open [the home page](http://localhost:3000).

Here Next.js chooses the page for each URL. The root layout wraps every page. Follow children through the body to see where the selected page fits.

[Source · `src/app/layout.tsx` · lines 19–22](../../src/app/layout.tsx#L19-L22)

```tsx
      <body>
        <Providers>{children}</Providers>
      </body>
    </html>
```

### Open the Vite version in the ticket lab

Follow [the two-terminal setup](../../../training/ticket-lab/README.md). Open index.html and find the root element. main.jsx connects React to that element and wraps App with a router and query client.

[Source · `training/ticket-lab/src/main.jsx` · lines 8–15](../../../training/ticket-lab/src/main.jsx#L8-L15)

```jsx
const client = new QueryClient();
createRoot(document.getElementById("root")).render(
	<BrowserRouter>
		<QueryClientProvider client={client}>
			<App />
		</QueryClientProvider>
	</BrowserRouter>,
);
```

Follow [App.jsx](../../../training/ticket-lab/src/App.jsx) to find the component for the home screen. Change the ticket lab heading locally, save and observe which browser tab updates. Keep the lab on port 5173 and CampusDesk on port 3000.

## 1.4 JSX inside TypeScript

JSX is markup embedded in JavaScript. A TSX file also supports TypeScript. In the header, quoted text supplies the image description and braces pass a number as the width. JSX uses className for CSS classes and self-closing tags for elements without children.

## 1.5 Find your way around

| Look here | What you will find |
| --- | --- |
| [src/app](../../src/app) | Pages, layouts and global styles |
| [src/components](../../src/components) | Reusable UI and interactive features |
| [public](../../public) | Assets such as campusdesk-logo.png served from the site root |
| [src/api](../../src/api) | The code that communicates with Spring |
| [tests](../../tests) | Executable examples of expected behavior |

## Try it yourself

Draw the header tree. In a local working copy change only the header link text to “Student sign in”. Predict whether its destination and the larger button below it will change. Check the page and undo the edit.

<details>
<summary>Trainer notes and expected result</summary>

Start by asking students to point at the matching words in the browser. Only the header text changes. The href still points to /sign-in and the second link has its own text. Ask which file would change every page's wrapper.

</details>

Next · [Create and use components](beginner-02-components.md)
