import { expect, test } from "bun:test";
import {
  initialTicketView,
  previewVote,
  ticketFilters,
  ticketReducer,
} from "../src/components/ticket-state";

test("creating a ticket clears the status filter and preserves My tickets", () => {
  const view = ticketReducer(
    { ...initialTicketView, mine: true },
    { type: "filter", status: "RESOLVED" },
  );
  const create = ticketReducer(view, {
    type: "dialog",
    dialog: { kind: "create" },
  });
  expect(
    ticketReducer(create, { type: "dialog", dialog: { kind: "closed" } }),
  ).toEqual(view);
  const created = ticketReducer(create, { type: "created", id: "123" });
  expect(created).toEqual({
    mine: true,
    dialog: { kind: "detail", id: "123" },
  });
  expect(
    ticketReducer(created, { type: "mine", checked: false }).dialog,
  ).toEqual({ kind: "detail", id: "123" });
});

test("a missing response ID closes the form without selecting a ticket", () => {
  const create = ticketReducer(initialTicketView, {
    type: "dialog",
    dialog: { kind: "create" },
  });
  expect(create.dialog).toEqual({ kind: "create" });
  expect(ticketReducer(create, { type: "created" }).dialog).toEqual({
    kind: "closed",
  });
});

const ticket = { id: "123", upvoteCount: 3, upvotedByCurrentUser: false };

test("a pending vote is local to the selected ticket and rolls back without mutating data", () => {
  expect(previewVote(ticket, ticket)).toEqual({
    ...ticket,
    upvoteCount: 4,
    upvotedByCurrentUser: true,
  });
  expect(previewVote(ticket, { id: "456" })).toBe(ticket);
  expect(previewVote(ticket).upvoteCount).toBe(3);
});

test("a live update never counts the same pending vote twice", () => {
  const updated = { ...ticket, upvoteCount: 5, upvotedByCurrentUser: true };
  expect(previewVote(updated, ticket)).toBe(updated);
  expect(previewVote(updated, updated).upvoteCount).toBe(4);
  expect(previewVote(ticket, updated)).toBe(ticket);
});

test("board filters omit dialog state and let each page supply its cursor", () => {
  expect(
    ticketFilters({
      mine: true,
      dialog: { kind: "detail", id: "123" },
      status: "OPEN",
    }),
  ).toEqual({
    status: "OPEN",
    view: "MINE",
  });
  expect(ticketFilters(initialTicketView).view).toBe("ALL");
});
