"use client";
import {
  Building2,
  ChevronDown,
  CircleUserRound,
  LayoutGrid,
  LogOut,
} from "lucide-react";
import { destinations } from "@/account-routing";
import { useSession, useSignOut } from "@/api/generated/platform";
import { Button } from "./ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "./ui/dropdown-menu";

export function AccountMenu({
  email,
  status,
}: {
  email: string;
  status?: string;
}) {
  const logout = useSignOut();
  const account = useSession({
    query: { retry: false, gcTime: 0, queryKey: ["session", email, status] },
  });
  const entries = account.data ? destinations(account.data) : [];
  const multiple = entries.length > 1;
  return (
    <>
      <DropdownMenu>
        <DropdownMenuTrigger
          render={<Button variant="outline" aria-label="Account menu" />}
        >
          <CircleUserRound />
          <span className="hidden sm:block truncate max-w-52">{email}</span>
          <ChevronDown />
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end" className="w-64">
          <p className="px-2 py-2 break-all text-xs text-muted-foreground">
            {email}
          </p>
          <DropdownMenuSeparator />
          {entries.length > 0 && (
            <DropdownMenuItem
              onClick={() =>
                window.location.assign(
                  multiple ? "/workspaces" : entries[0].href,
                )
              }
            >
              <LayoutGrid />
              {multiple ? "Switch workspace" : "Open workspace"}
            </DropdownMenuItem>
          )}
          <DropdownMenuItem onClick={() => window.location.assign("/setup")}>
            <Building2 />
            Campus setup and status
          </DropdownMenuItem>
          <DropdownMenuSeparator />
          <DropdownMenuItem
            disabled={logout.isPending}
            onClick={() =>
              logout.mutate(undefined, {
                onSuccess: () => window.location.replace("/"),
              })
            }
          >
            <LogOut />
            Sign out
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
      {logout.isError && (
        <span role="alert">Couldn’t sign out. Try again.</span>
      )}
    </>
  );
}
