import { readBoard, saveBoard } from "../../board";

export async function GET() {
	return Response.json(await readBoard());
}

async function change(request) {
	if (request.headers.get("X-CampusDesk-Lab") !== "practice") {
		return Response.json({ error: "Use the practice board." }, { status: 403 });
	}
	const rows = await readBoard();
	const body = await request.json().catch(() => null);
	const index = rows.findIndex((row) => row.id === body?.id);
	if (request.method === "POST") {
		const subject =
			typeof body?.subject === "string" ? body.subject.trim() : "";
		if (!/^[a-zA-Z0-9 .-]{1,48}$/.test(subject) || rows.length >= 8) {
			return Response.json(
				{ error: "Use a short subject and at most eight tickets." },
				{ status: 400 },
			);
		}
		rows.push({ id: crypto.randomUUID(), subject, status: "OPEN" });
	} else if (index < 0) {
		return Response.json({ error: "Ticket not found." }, { status: 404 });
	} else if (request.method === "PUT") {
		rows[index] = { ...rows[index], status: "RESOLVED" };
	} else {
		rows.splice(index, 1);
	}
	await saveBoard(rows);
	return Response.json(rows);
}

export { change as POST, change as PUT, change as DELETE };
