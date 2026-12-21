import "server-only";
import { cookies } from "next/headers";
import { readResponse } from "./response";

export async function serverRequest<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const backend = process.env.BACKEND_URL ?? "http://127.0.0.1:8080";
  const headers = new Headers(options.headers);
  // A server-side fetch has no browser cookie jar. Forward only the session.
  const session = (await cookies()).get("session");
  if (session)
    headers.set("cookie", `session=${encodeURIComponent(session.value)}`);

  const response = await fetch(`${backend}${path}`, {
    ...options,
    headers,
    cache: "no-store",
    redirect: "error",
  });
  return readResponse<T>(response);
}
