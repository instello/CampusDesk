# CampusDesk

[![CampusDesk frontend on main](https://github.com/instello/CampusDesk/actions/workflows/frontend.yml/badge.svg?branch=main&event=push)](https://github.com/instello/CampusDesk/actions/workflows/frontend.yml?query=branch%3Amain+event%3Apush)
[![CampusDesk backend on main](https://github.com/instello/CampusDesk/actions/workflows/backend.yml/badge.svg?branch=main&event=push)](https://github.com/instello/CampusDesk/actions/workflows/backend.yml?query=branch%3Amain+event%3Apush)

CampusDesk is a campus help desk where students submit support requests, staff
track and resolve them, and administrators manage request categories. Campus
representatives can request a workspace for their institution, and platform
administrators review those requests.

[Getting started](#getting-started) · [How GitHub Actions works](#how-github-actions-works) · [Feature specifications](docs/specifications/README.md) · [Project flows](docs/flows/README.md) · [Frontend course](frontend/docs/course/README.md)

## Getting started

Use two terminals, both starting in the repository root. Start the Spring Boot
backend first, then run the Next.js frontend.

### Prerequisites

- **Backend** — JDK 25, Docker with Docker Compose, and OpenSSL. The repository includes the Maven wrapper.
- **Frontend** — Node.js 20.9 or newer and Bun 1.3.14.

### 1. Start the backend

In the first terminal, start Docker and create your local configuration.
Skip the copy command if you already have a `backend/.env` file.

```sh
cd backend
cp .env.example .env
openssl rand -hex 32
```

Open `backend/.env` in your editor.

- Paste the generated value after `CAMPUSDESK_OTP_SECRET=`. Keep this secret local.
- Use `admin@example.edu` for `CAMPUSDESK_ADMIN_EMAIL` or choose your own admin email.
- Keep `CAMPUSDESK_SECURE_COOKIE=false` for local HTTP. The example database settings already match Docker Compose.

From the same terminal, start PostgreSQL, Redis, Mailpit, and the API.

```sh
docker compose up -d --wait
./mvnw spring-boot:run
```

Leave the backend running. Open [the API specification](http://localhost:8080/v3/api-docs)
to check that the server returns JSON.

### 2. Start the frontend

Open a second terminal at the `CampusDesk` repository root. **Run `bun install`
inside `CampusDesk/frontend`**, where `package.json` and `bun.lock` are located.
Start the development server from that same folder.

```sh
cd frontend
bun install
bun run dev
```

Open [CampusDesk](http://localhost:3000). Next.js forwards API requests to
`http://127.0.0.1:8080` by default. No frontend environment file is needed
for this setup.

### 3. Check local email in Mailpit

Open the [Mailpit inbox](http://localhost:8025) in a separate tab. With the
default settings, Mailpit captures all outgoing email locally, including
sign-in codes and campus review decisions. Nothing goes to a real inbox.
Port `1025` receives email from the backend. Use port `8025` in your browser.

After requesting a code, find the newest message addressed to the email you
entered. Open it, copy the code, and return to the tab that requested it.
Requesting another code replaces the previous one.

If the inbox won't open, run `docker compose ps` from `backend/` and check
that Mailpit is running. If the inbox is empty, check the backend terminal
for mail delivery errors.

### 4. Sign in as a platform administrator

1. Open [Platform sign-in](http://localhost:3000/platform/sign-in).
2. Enter the email you set in `CAMPUSDESK_ADMIN_EMAIL` and request a code.
3. Copy the latest code for the admin address from [Mailpit](http://localhost:8025).
4. Enter the code on the sign-in page to open the platform console.

### 5. Try the campus approval flow

1. Open [Campus setup](http://localhost:3000/setup) in another tab. Use a
   representative email such as `rep@example.edu` and verify it with the code
   sent to that address in Mailpit.
2. Enter your name, job title, campus name, website (for example,
   `https://example.edu`), and location. Submit the request.
3. Return to the [platform console](http://localhost:3000/platform), refresh
   the request list, open the new request, and approve it.
4. In Mailpit, open the approval email addressed to `rep@example.edu` and
   follow the workspace link.
5. Open the workspace with the representative account. An active session
   continues directly. If signed out, verify the representative email through
   Mailpit to access the workspace as its first campus admin.

### Stop the local services

Press `Ctrl+C` in each terminal, then run `docker compose stop` from `backend/`
to stop PostgreSQL, Redis, and Mailpit.

For backend tests, project structure, and database setup, see the
[backend README](backend/README.md).

## How GitHub Actions works

CampusDesk uses **continuous integration (CI)** to test and build changes
automatically. Both workflows run when you open or update a pull request
and when a commit lands on `main`. The badges above show push results for
`main`. To check your own pull request before merging, open its **Checks** tab.

Each workflow runs independently on a fresh Ubuntu machine called a **runner**.
The runner checks out the code, installs the tools and runs the steps in order.
If a command fails, later build steps can be skipped. A successful run means
the checks passed and the builds completed. Neither workflow deploys the app.

| Workflow | What the runner checks |
| --- | --- |
| [Frontend](.github/workflows/frontend.yml) | Uses Node.js 22 and Bun 1.4.5. Installs locked dependencies, checks code style and TypeScript, runs the tests and builds the Next.js app. It then builds the [ticket lab](training/ticket-lab/README.md) and its API. |
| [Backend](.github/workflows/backend.yml) | Uses Java 25 and the Maven wrapper. Testcontainers starts isolated PostgreSQL and Redis instances for integration tests. Maven runs the tests and packages the Spring Boot application as an executable JAR. |

### Run the same checks locally

Start each block from the repository root. Run the block that matches the
failed step. The `--frozen-lockfile` flag makes Bun stop if installing the
dependencies would require changing the committed lockfile.

**Frontend**

```sh
cd frontend
bun install --frozen-lockfile
bun run lint
bunx tsc --noEmit
bun test tests
bun run build
```

**Ticket lab** — This is the last step of the frontend workflow.

```sh
cd training/ticket-lab
bun install --frozen-lockfile
bun run build
bun run build:api
```

**Backend** — Start Docker first. On Windows, use `mvnw.cmd` in place of `./mvnw`.

```sh
cd backend
./mvnw --batch-mode --no-transfer-progress -DfailIfNoTests=true clean verify
```

`clean` removes previous build output. `verify` runs the Maven build through
testing, packaging and verification. The build also fails if Maven finds no
tests. Look in `backend/target/` for the JAR and `backend/target/surefire-reports/`
for individual test results.

### Investigate a failed check

1. Click a badge for a `main` run or open **Checks** on your pull request.
   Match the commit ID to the change you want to inspect.
2. Open the **checks** job and expand the first failed step. Look above the
   exit code for the command, file name or test that failed.
3. Reproduce the failure locally. For example, if `bunx tsc --noEmit` reports
   an incorrect prop type, start in `frontend/` and run that command again.
   A failure during checkout happens before any application tests run.
4. Fix the cause, rerun the relevant block and push the correction to your
   branch. Check the new run for that commit.
