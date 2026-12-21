import { cookies } from "next/headers";

const cookieName = "campusdesk-practice";
const initial = [{ id: "1", subject: "Library Wi-Fi", status: "OPEN" }];

function validTicket(ticket) {
	return (
		typeof ticket?.id === "string" &&
		typeof ticket.subject === "string" &&
		/^[a-zA-Z0-9 .-]{1,48}$/.test(ticket.subject) &&
		["OPEN", "RESOLVED"].includes(ticket.status)
	);
}

export async function readBoard() {
	const raw = (await cookies()).get(cookieName)?.value;
	if (!raw) return [...initial];
	try {
		const rows = JSON.parse(raw);
		if (Array.isArray(rows) && rows.length <= 8 && rows.every(validTicket))
			return rows;
	} catch {
		// A malformed practice cookie falls back to the example ticket.
	}
	return [...initial];
}

export async function saveBoard(rows) {
	(await cookies()).set(cookieName, JSON.stringify(rows), {
		httpOnly: true,
		sameSite: "strict",
		path: "/",
	});
}

export async function resetBoard() {
	(await cookies()).delete(cookieName);
}
