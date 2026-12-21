# CampusDesk ticket lab

Use the lab for classroom exercises that need a second router, a different form library or destructive practice operations. The lab has no Spring connection. It keeps a maximum of eight fictional tickets in a browser cookie. Everyone using the same browser profile shares the practice board on this host. Use fictional subjects only.

## Start both servers

Use Bun and Node.js 22.12 or newer in the Node 22 series. Open two terminals at the repository root. In the first terminal run

```sh
cd training/ticket-lab
bun install --frozen-lockfile
bun run api
```

In the second terminal run

```sh
cd training/ticket-lab
bun run dev
```

Use [the Vite board](http://127.0.0.1:5173) and [the Next.js trainer controls](http://127.0.0.1:3100) in the same browser. Use 127.0.0.1 for both addresses so both pages see the same lab cookie. Run the servers on your own machine. The dev proxy in [vite.config.js](vite.config.js) forwards only the practice API. The static build alone cannot supply the API.

## Demonstrate in five minutes

1. On Home enter **Projector** and submit. Follow the link to the new ticket and point out the ID in its URL.
2. Resolve the ticket. Return Home and select **Open only**. Switch to **React Query**. The shared filter still hides the resolved ticket.
3. Clear the filter. Open Projector, delete it and return Home. Only the sample Wi-Fi ticket remains.
4. Delete the sample too. Choose **Trainer controls** and **Restore the sample ticket**, then reopen the board. This resets only this browser's practice data.
5. In Network compare the manual Fetch screen and parallel query screen. To demonstrate failure stop the API, reload the board, then restart the API and reload.

## Check the exercise

From a third terminal in this directory run `bun run check` with both servers running. The check uses a separate cookie and exercises the API and reset form. Run `bun run build` for the Vite bundle and `bun run build:api` for the Next.js application. Stop the dev servers with Ctrl+C after class.

[Return to the course plan](../../frontend/docs/course/README.md)
