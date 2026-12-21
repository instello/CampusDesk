import type { SubmitEvent } from "react";
import type { ResolveTicket } from "@/api/generated/models";
import { Button } from "./ui/button";
import { Textarea } from "./ui/textarea";

export type ResolutionInput = {
  ticketId: string;
  data: ResolveTicket;
};

type Props = {
  ticketId: string;
  busy: boolean;
  onResolve: (input: ResolutionInput) => void;
};

export function ResolveTicketForm({ ticketId, busy, onResolve }: Props) {
  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;

    const fields = new FormData(event.currentTarget);
    // The ID belongs in the URL. Only the summary goes in the JSON body.
    onResolve({
      ticketId,
      data: { summary: String(fields.get("summary") ?? "") },
    });
  }

  return (
    <form className="grid gap-4 border-t pt-4" onSubmit={handleSubmit}>
      <label
        htmlFor="ticket-summary"
        className="grid gap-2 text-sm font-medium"
      >
        Resolution summary
        <Textarea id="ticket-summary" name="summary" required disabled={busy} />
      </label>
      <Button type="submit" disabled={busy}>
        Resolve ticket
      </Button>
    </form>
  );
}
