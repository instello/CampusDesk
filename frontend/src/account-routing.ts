import type { SessionResponse } from "@/api/generated/models";

// A recognized path can be used for navigation. The destination still checks access.
export function safeNext(value: unknown) {
  if (typeof value !== "string") return;
  if (
    value === "/platform" ||
    value === "/setup" ||
    value === "/workspaces" ||
    value === "/getting-started"
  )
    return value;
  if (
    /^\/campuses\/[a-z0-9-]+$/.test(value) ||
    /^\/platform\/requests\/[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(
      value,
    )
  )
    return value;
}

export function signInUrl(next: string) {
  return safeNext(next) ? `/sign-in?next=${next}` : "/sign-in";
}

export type WorkspaceEntry = {
  href: string;
  name: string;
  role: string;
};

export function destinations(account: SessionResponse): WorkspaceEntry[] {
  const entries = account.platformAdmin
    ? [{ href: "/platform", name: "Platform console", role: "Platform Admin" }]
    : [];
  for (const member of account.memberships ?? []) {
    const campus = member.slug || member.campusId;
    if (!campus || !member.role || !member.campusName) continue;
    entries.push({
      href: `/campuses/${encodeURIComponent(campus)}`,
      name: member.campusName,
      role: {
        CAMPUS_ADMIN: "Campus Admin",
        STAFF: "Staff",
        STUDENT: "Student",
      }[member.role],
    });
  }
  return entries;
}

export async function chooseDestination(
  entries: readonly WorkspaceEntry[],
  next: unknown,
  hasSetupRequest: () => Promise<boolean>,
) {
  const requested = safeNext(next);
  if (requested) return requested;

  if (entries.length > 1) return "/workspaces";
  if (entries.length === 1) return entries[0].href;

  // Only accounts without a workspace need this extra API call.
  return (await hasSetupRequest()) ? "/setup" : "/getting-started";
}
