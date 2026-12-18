This is a [Next.js](https://nextjs.org) project bootstrapped with [`create-next-app`](https://nextjs.org/docs/app/api-reference/cli/create-next-app).

## Getting Started

First, run the development server:

```bash
npm run dev
# or
yarn dev
# or
pnpm dev
# or
bun dev
```

Open [http://localhost:3000](http://localhost:3000) with your browser to see the result.

You can start editing the page by modifying `app/page.tsx`. The page auto-updates as you edit the file.

This project uses [`next/font`](https://nextjs.org/docs/app/building-your-application/optimizing/fonts) to automatically optimize and load [Geist](https://vercel.com/font), a new font family for Vercel.

## Learn More

To learn more about Next.js, take a look at the following resources:

- [Next.js Documentation](https://nextjs.org/docs) - learn about Next.js features and API.
- [Learn Next.js](https://nextjs.org/learn) - an interactive Next.js tutorial.

You can check out [the Next.js GitHub repository](https://github.com/vercel/next.js) - your feedback and contributions are welcome!

## Deploy on Vercel

The easiest way to deploy your Next.js app is to use the [Vercel Platform](https://vercel.com/new?utm_medium=default-template&filter=next.js&utm_source=create-next-app&utm_campaign=create-next-app-readme) from the creators of Next.js.

Check out our [Next.js deployment documentation](https://nextjs.org/docs/app/building-your-application/deploying) for more details.

## Shared sign-in

Use `/sign-in` for every account. The server honors a validated internal return path first and checks access at the destination. Without a return path it uses the active memberships and platform grant from `GET /api/auth/session`.

- One destination opens directly. Multiple destinations open `/workspaces`.
- With no destinations, a setup request opens `/setup`. Otherwise the user sees `/getting-started`.
- The account menu lets users switch workspaces, open setup or sign out across CampusDesk.
- Run `bun test tests` to check routing and return path validation.

### Platform admin access

1. Start the [backend and local services](../backend/README.md). Use the configured platform admin email and local Mailpit for testing.
2. Run `bun install` and `bun dev` in this directory.
3. Open [/sign-in](http://localhost:3000/sign-in). Request a code and enter the latest six digits from [Mailpit](http://localhost:8025).
4. Open `/platform` to review campus requests. Open a request to see its history, ask a question, approve it, or decline it with a reason. Send questions directly. Confirm approvals and declines in the dialog. All actions use the current admin session.

### Campus setup

Visit `/setup` to verify a representative email, submit a request, track its status, and reply to questions. After approval, open the workspace link directly with the same session.

Next.js proxies `/api/csrf`, `/api/platform/*`, `/api/campus-access/*`, `/api/auth/*`, and `/api/campuses/*` to `http://127.0.0.1:8080`. Set `BACKEND_URL` before starting development or building to change the upstream origin. The browser sends same-origin cookies, and the request helper fetches a fresh CSRF token before each POST.

### Regenerate the API client

Run `bun run api:generate` with Spring running. Orval reads operations and shared error schemas from `http://127.0.0.1:8080/v3/api-docs`. Set `OPENAPI_URL` to override the schema location. Commit the generated TanStack Query client in `src/api/generated` with any contract changes. Keep transport changes in `src/api/request.ts`.

### Server-side navigation checks

- Make session and data-dependent navigation decisions in server pages before rendering protected UI. Use Next.js `redirect()` for redirects.
- Import reads for guards from `src/api/generated/server.ts`. Add the required operation IDs to the server target in `orval.config.ts` and run `bun run api:generate` to regenerate both clients.
- The server transport calls Spring directly with the shared session cookie and caching disabled. Set the same `BACKEND_URL` at build and runtime.
- Keep interactive OTP and sign-out mutations in the browser client so Spring can set or clear cookies through the same-origin proxy.
