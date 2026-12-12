import "server-only";
import { redirect } from "next/navigation";
import { session } from "@/api/generated/server";
import { ApiError, ApiErrorCode } from "@/api/request";
import { SessionRefresh } from "./session-refresh";

export async function checkPlatformAccess(page: "dashboard" | "sign-in") {
  let email: string | undefined;
  try {
    email = (await session()).email;
    if (!email) throw new Error("Missing session email");
  } catch (error) {
    if (error instanceof ApiError && error.code === ApiErrorCode.UNAUTHORIZED) {
      if (page === "dashboard") redirect("/platform/sign-in");
      return { state: "signed-out" } as const;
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
          <SessionRefresh retry />
        </main>
      ),
    } as const;
  }
  if (page === "sign-in") redirect("/platform");
  return { state: "signed-in", email } as const;
}
