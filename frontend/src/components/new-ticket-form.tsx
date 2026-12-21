import type { SubmitEvent } from "react";
import type { SubmitTicket } from "@/api/generated/models";
import { Button } from "./ui/button";
import { Input } from "./ui/input";
import { Textarea } from "./ui/textarea";

type Props = {
  busy: boolean;
  error?: string;
  onCreate: (data: SubmitTicket) => void;
};

export default function NewTicketForm({ busy, error, onCreate }: Props) {
  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;

    const fields = new FormData(event.currentTarget);
    onCreate({
      subject: String(fields.get("subject") ?? ""),
      description: String(fields.get("description") ?? ""),
    });
  }

  return (
    <form className="grid gap-4" onSubmit={handleSubmit}>
      <label
        htmlFor="ticket-subject"
        className="grid gap-2 text-sm font-medium"
      >
        Subject
        <Input id="ticket-subject" name="subject" required disabled={busy} />
      </label>
      <label
        htmlFor="ticket-description"
        className="grid gap-2 text-sm font-medium"
      >
        Description
        <Textarea
          id="ticket-description"
          name="description"
          className="min-h-28"
          required
          disabled={busy}
        />
      </label>
      {error && <p role="alert">{error}</p>}
      <Button type="submit" disabled={busy}>
        Submit ticket
      </Button>
    </form>
  );
}
