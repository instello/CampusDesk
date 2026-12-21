import { type NextRequest, NextResponse } from "next/server";
import { safeNext, signInUrl } from "./account-routing";

export function proxy(request: NextRequest) {
  // A cookie can be expired. Always let the page and Spring verify it.
  if (request.method !== "GET" || request.cookies.has("session")) {
    return NextResponse.next();
  }

  const path = safeNext(request.nextUrl.pathname);
  if (!path) return NextResponse.next();

  const response = NextResponse.redirect(new URL(signInUrl(path), request.url));
  response.headers.set("Cache-Control", "private, no-store");
  return response;
}

export const config = {
  matcher: [
    "/workspaces",
    "/getting-started",
    "/setup",
    "/campuses/:campus",
    "/platform",
    "/platform/requests/:request",
  ],
};
