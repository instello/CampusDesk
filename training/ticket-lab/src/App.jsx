import React, { useEffect, useState } from "react";
import { Link, Outlet, Route, Routes, useParams } from "react-router";
import { useForm } from "react-hook-form";
import { useQueries } from "@tanstack/react-query";
import { create } from "zustand";
import { loadBoard, pause, request, updateBoard } from "./api";

const useView = create((set) => ({
	openOnly: false,
	toggle: () => set((state) => ({ openOnly: !state.openOnly })),
}));

function Layout() {
	const openOnly = useView((state) => state.openOnly);
	const toggle = useView((state) => state.toggle);
	return (
		<main>
			<h1>CampusDesk · Ticket lab</h1>
			<p>Practice only. Use fictional subjects.</p>
			<nav>
				<Link to="/">Home</Link>
				<Link to="/query">React Query</Link>
				<a href="http://127.0.0.1:3100">Trainer controls</a>
				<label>
					<input type="checkbox" checked={openOnly} onChange={toggle} /> Open
					only
				</label>
			</nav>
			<Outlet />
		</main>
	);
}

function List({ rows }) {
	const openOnly = useView((state) => state.openOnly);
	const visible = rows.filter((row) => !openOnly || row.status === "OPEN");
	if (!visible.length) return <p>No matching tickets.</p>;
	return (
		<ul>
			{visible.map((row) => (
				<li key={row.id}>
					<Link to={"/tickets/" + row.id}>{row.subject}</Link> · {row.status}
				</li>
			))}
		</ul>
	);
}

function Board() {
	const { id } = useParams();
	const [rows, setRows] = useState([]);
	const [rooms, setRooms] = useState([]);
	const [loading, setLoading] = useState(true);
	const [saving, setSaving] = useState(false);
	const [error, setError] = useState("");
	const {
		register,
		handleSubmit,
		reset,
		formState: { errors },
	} = useForm();

	useEffect(() => {
		let active = true;
		pause(300)
			.then(loadBoard)
			.then(([tickets, rooms]) => {
				if (active) {
					setRows(tickets);
					setRooms(rooms);
				}
			})
			.catch((error) => {
				if (active) setError(error.message);
			})
			.finally(() => {
				if (active) setLoading(false);
			});
		return () => {
			active = false;
		};
	}, []);

	async function save(method, data) {
		setSaving(true);
		setError("");
		try {
			setRows(await updateBoard(method, data));
			if (method === "POST") reset();
		} catch (error) {
			setError(error.message);
		} finally {
			setSaving(false);
		}
	}

	if (loading) return <p>Loading tickets and rooms…</p>;
	const ticket = rows.find((row) => row.id === id);
	return (
		<>
			{error && <p role="alert">{error} Check the lab API and reload.</p>}
			{id ? (
				<section>
					{ticket ? (
						<>
							<h2>{ticket.subject}</h2>
							<p>{ticket.status}</p>
							<button
								disabled={saving || ticket.status === "RESOLVED"}
								onClick={() => save("PUT", { id })}
							>
								Resolve
							</button>
							<button disabled={saving} onClick={() => save("DELETE", { id })}>
								Delete practice ticket
							</button>
						</>
					) : (
						<p>Ticket unavailable.</p>
					)}
					<Link to="/">Back to board</Link>
				</section>
			) : (
				<>
					<h2>Manual Fetch</h2>
					<p>Example locations · {rooms.join(", ")}</p>
					<form onSubmit={handleSubmit((data) => save("POST", data))}>
						<label>
							Subject{" "}
							<input
								maxLength={48}
								{...register("subject", {
									required: true,
									pattern: /^(?=.*[A-Za-z0-9])[A-Za-z0-9 .-]+$/,
								})}
							/>
						</label>
						<button disabled={saving}>Add ticket</button>
						{errors.subject && (
							<p role="alert">Use letters, numbers, spaces, dots or hyphens.</p>
						)}
					</form>
					<List rows={rows} />
				</>
			)}
		</>
	);
}

function QueryBoard() {
	const [tickets, rooms] = useQueries({
		queries: [
			{
				queryKey: ["practice"],
				queryFn: () => request("/api/practice"),
				gcTime: 0,
			},
			{ queryKey: ["rooms"], queryFn: () => request("/rooms.json") },
		],
	});
	if (tickets.isError || rooms.isError)
		return <p role="alert">Check the lab API and reload.</p>;
	if (tickets.isPending || rooms.isPending) return <p>Loading…</p>;
	return (
		<>
			<h2>Parallel queries</h2>
			<p>{rooms.data.join(", ")}</p>
			<List rows={tickets.data} />
		</>
	);
}

export default function App() {
	return (
		<Routes>
			<Route element={<Layout />}>
				<Route index element={<Board />} />
				<Route path="tickets/:id" element={<Board />} />
				<Route path="query" element={<QueryBoard />} />
			</Route>
		</Routes>
	);
}
