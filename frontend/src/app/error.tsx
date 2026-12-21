"use client";

import { useQueryErrorResetBoundary } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";

export default function PageError({ retry }: { retry: () => void }) {
  const { reset } = useQueryErrorResetBoundary();
  return (
    <main className="grid min-h-dvh place-content-center gap-4 p-6 text-center">
      <h1 className="text-xl font-semibold">We couldn’t load this page</h1>
      <p role="alert">Try again or return to the home page.</p>
      <Button
        onClick={() => {
          reset();
          retry();
        }}
      >
        Try again
      </Button>
      <a href="/" className="underline">
        Return home
      </a>
    </main>
  );
}
