import "server-only";
import { cookies } from "next/headers";
import { readResponse } from "./request";

export async function serverRequest<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const backend = process.env.BACKEND_URL ?? "http://127.0.0.1:8080";
  const headers = new Headers(options.headers);
  const session = (await cookies()).get("platform_session");
  if (session)
    headers.set(
      "cookie",
      `platform_session=${encodeURIComponent(session.value)}`,
    );
  const response = await fetch(`${backend}${path}`, {
    ...options,
    headers,
    cache: "no-store",
    redirect: "error",
  });
  return readResponse<T>(response);
}
