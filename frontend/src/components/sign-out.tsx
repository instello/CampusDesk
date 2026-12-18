"use client";
import { useSignOut } from "@/api/generated/platform";
import { Button } from "@/components/ui/button";
export default function SignOut() {
  const exit = useSignOut();
  return (
    <>
      <Button
        disabled={exit.isPending}
        onClick={() =>
          exit.mutate(undefined, {
            onSuccess: () => window.location.replace("/"),
          })
        }
      >
        Sign out
      </Button>
      {exit.isError && <p role="alert">Couldn’t sign out. Try again.</p>}
    </>
  );
}
