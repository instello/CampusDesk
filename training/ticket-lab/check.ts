import assert from "node:assert/strict";

const board = "http://127.0.0.1:5173";
const trainer = "http://127.0.0.1:3100";
let cookie = "";
async function send(method: string, data?: Record<string, string>) {
	const response = await fetch(board + "/api/practice", {
		method,
		headers: {
			cookie,
			"Content-Type": "application/json",
			"X-CampusDesk-Lab": "practice",
		},
		body: JSON.stringify(data),
	});
	cookie = response.headers.get("set-cookie")?.split(";")[0] ?? cookie;
	assert.equal(response.status, 200);
	return response.json() as Promise<{ id: string; status: string }[]>;
}
assert.equal((await send("GET")).length, 1);
const added = await send("POST", { subject: "Projector" });
const id = added[1].id;
assert.equal((await send("PUT", { id }))[1].status, "RESOLVED");
assert.equal((await send("DELETE", { id })).length, 1);
assert.equal((await send("DELETE", { id: "1" })).length, 0);
assert.equal((await send("GET")).length, 0);
const response = await fetch(trainer, { headers: { cookie } });
const action = (await response.text()).match(
	/name="(\$ACTION_ID_[a-z0-9]+)"/,
)?.[1];
assert.ok(action);
const form = new FormData();
form.set(action, "");
const reset = await fetch(trainer, {
	method: "POST",
	headers: { cookie, origin: trainer },
	body: form,
});
assert.equal(reset.status, 200);
assert.match(reset.headers.get("set-cookie") ?? "", /campusdesk-practice=;/);
cookie = "";
assert.equal((await send("GET")).length, 1);
console.log("Practice API and trainer reset passed");
