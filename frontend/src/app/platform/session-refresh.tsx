"use client";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { Button } from "@/components/ui/button";

// Re-run the server guard when a tab becomes active or a session may have expired.
export function SessionRefresh({ retry = false }: { retry?: boolean }) {
  const router = useRouter();
  useEffect(() => {
    const refresh = () => {
      if (!document.hidden) router.refresh();
    };
    const timer = setInterval(refresh, 60000);
    document.addEventListener("visibilitychange", refresh);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", refresh);
    };
  }, [router]);
  return retry ? (
    <Button onClick={() => router.refresh()}>Try again</Button>
  ) : null;
}
