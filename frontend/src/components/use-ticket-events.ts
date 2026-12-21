import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect } from "react";
import { getListTicketsUrl } from "@/api/generated/platform";

export function useTicketEvents(campus: string) {
  const client = useQueryClient();
  // Keep the same handler across renders so opening a dialog cannot reconnect the stream.
  const refresh = useCallback(
    () => client.invalidateQueries({ queryKey: ["tickets", campus] }),
    [client, campus],
  );

  useEffect(() => {
    if (typeof EventSource === "undefined") return;
    const stream = new EventSource(`${getListTicketsUrl(campus)}/events`);
    // Also catch changes between the initial read and subscription or reconnect.
    stream.onopen = refresh;
    stream.onmessage = refresh;
    return () => stream.close();
  }, [campus, refresh]);

  return refresh;
}
