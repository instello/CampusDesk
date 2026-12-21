import type {
  ListTicketsParams,
  ListTicketsStatus,
  TicketItem,
} from "@/api/generated/models";

export type TicketDialog =
  | { kind: "closed" }
  | { kind: "create" }
  | { kind: "detail"; id: string };

export type TicketView = {
  status?: ListTicketsStatus;
  mine: boolean;
  dialog: TicketDialog;
};

export const initialTicketView: TicketView = {
  mine: false,
  dialog: { kind: "closed" },
};

type Action =
  | { type: "filter"; status?: ListTicketsStatus }
  | { type: "mine"; checked: boolean }
  | { type: "dialog"; dialog: TicketDialog }
  | { type: "created"; id?: string };

export function ticketReducer(state: TicketView, action: Action): TicketView {
  switch (action.type) {
    case "filter":
      return { ...state, status: action.status };
    case "mine":
      return { ...state, mine: action.checked };
    case "dialog":
      return { ...state, dialog: action.dialog };
    case "created":
      // A new ticket must be visible even if we were viewing resolved tickets.
      return {
        ...state,
        status: undefined,
        dialog: action.id
          ? { kind: "detail", id: action.id }
          : { kind: "closed" },
      };
  }
}

type Vote = Pick<TicketItem, "id" | "upvotedByCurrentUser">;

// Overlay the intended vote on the latest server data. A stream refresh can
// already include this vote, so compare the flags before changing the count.
export function previewVote(item: TicketItem, pending?: Vote): TicketItem {
  if (!pending?.id || pending.id !== item.id) return item;
  const upvoted = !pending.upvotedByCurrentUser;
  if (Boolean(item.upvotedByCurrentUser) === upvoted) return item;
  return {
    ...item,
    upvotedByCurrentUser: upvoted,
    upvoteCount: Math.max(0, (item.upvoteCount ?? 0) + (upvoted ? 1 : -1)),
  };
}

// The query chooses a cursor for each page. Filters stay the same across pages.
export function ticketFilters({
  status,
  mine,
}: TicketView): Omit<ListTicketsParams, "cursor"> {
  return { status, view: mine ? "MINE" : "ALL" };
}
