# CampusDesk

CampusDesk is a campus help desk where students submit support requests, staff
track and resolve them, and administrators manage request categories. Campus
representatives can request a workspace for their institution, and platform
administrators review those requests.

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
5. Request a new sign-in code for the representative email and retrieve it
   from Mailpit. The workspace requires a separate sign-in from campus setup.
   After verification, you can access the workspace as its first campus admin.

### Stop the local services

Press `Ctrl+C` in each terminal, then run `docker compose stop` from `backend/`
to stop PostgreSQL, Redis, and Mailpit.

For backend tests, project structure, and database setup, see the
[backend README](backend/README.md).
