import { readBoard, resetBoard } from "./board";

async function resetExercise() {
	"use server";
	await resetBoard();
}

export default async function Trainer() {
	const rows = await readBoard();
	return (
		<main>
			<h1>CampusDesk ticket lab</h1>
			<p>
				{rows.length} practice tickets in this browser. Use fictional data only.
			</p>
			<form action={resetExercise}>
				<button type="submit">Restore the sample ticket</button>
			</form>
			<p>Reload the practice board after resetting.</p>
			<a href="http://127.0.0.1:5173">Open the student board</a>
		</main>
	);
}
