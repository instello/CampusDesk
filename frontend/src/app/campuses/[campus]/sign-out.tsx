"use client";
import { useSignOutMember } from "@/api/generated/platform";
import { Button } from "@/components/ui/button";
export default function MemberSignOut() {
  const exit = useSignOutMember();
  return (
    <>
      <Button
        disabled={exit.isPending}
        onClick={() =>
          exit.mutate(undefined, { onSuccess: () => window.location.reload() })
        }
      >
        Sign out
      </Button>
      {exit.isError && <p role="alert">Couldn’t sign out. Try again.</p>}
    </>
  );
}
