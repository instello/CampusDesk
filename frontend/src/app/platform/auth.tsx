import "server-only";
import { redirect } from "next/navigation";
import { signInUrl } from "@/account-routing";
import { session } from "@/api/generated/server";
import { ApiError, ApiErrorCode } from "@/api/request";
import SignOut from "@/components/sign-out";
import { SessionRefresh } from "./session-refresh";

export async function checkPlatformAccess(path: string) {
  let email: string | undefined;
  try {
    const account = await session();
    if (!account.platformAdmin) throw new ApiError(403, ApiErrorCode.FORBIDDEN);
    email = account.email;
    if (!email) throw new Error("Missing session email");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      redirect(signInUrl(path));
    }
    const denied =
      error instanceof ApiError && error.code === ApiErrorCode.FORBIDDEN;
    return {
      state: "error",
      fallback: (
        <main className="min-h-dvh grid place-content-center text-center gap-4 p-6">
          <p role="alert">
            {denied
              ? "Access denied. A platform admin account is required."
              : "Unable to check your session. Make sure the backend is available."}
          </p>
          {denied && (
            <>
              <a href="/workspaces">My workspaces</a>
              <SignOut />
            </>
          )}
          <SessionRefresh retry />
        </main>
      ),
    } as const;
  }
  return { state: "signed-in", email } as const;
}
