export async function request(url, options) {
	const response = await fetch(url, options);
	if (!response.ok)
		throw new Error("Request failed (HTTP " + response.status + ")");
	return response.json();
}

export function loadBoard() {
	return Promise.all([request("/api/practice"), request("/rooms.json")]);
}

export function updateBoard(method, data) {
	return request("/api/practice", {
		method,
		headers: {
			"Content-Type": "application/json",
			"X-CampusDesk-Lab": "practice",
		},
		body: JSON.stringify(data),
	});
}

// Turn a one-shot browser timer into a promise for the loading-state exercise.
export function pause(milliseconds) {
	return new Promise((resolve) => setTimeout(resolve, milliseconds));
}
