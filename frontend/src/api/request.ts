import type { CsrfResponse } from "./generated/models";
import { readResponse } from "./response";

export { ApiError, ApiErrorCode, readResponse } from "./response";

// Orval supplies the URL, HTTP method and serialized body for each operation.
export async function apiRequest<T>(
  url: string,
  options: RequestInit = {},
): Promise<T> {
  const headers = new Headers(options.headers);
  const method = options.method?.toUpperCase() ?? "GET";

  if (requiresCsrfToken(method)) {
    const token = await fetchCsrfToken(options.signal);
    headers.set("X-XSRF-TOKEN", token);
  }

  const response = await fetch(url, {
    ...options,
    headers,
    credentials: "same-origin",
    cache: "no-store",
  });
  return readResponse<T>(response);
}

function requiresCsrfToken(method: string) {
  return (
    method === "POST" ||
    method === "PATCH" ||
    method === "PUT" ||
    method === "DELETE"
  );
}

async function fetchCsrfToken(signal: RequestInit["signal"]): Promise<string> {
  // The browser handles the cookie. We copy the JSON token into the write header.
  const response = await fetch("/api/csrf", {
    method: "GET",
    credentials: "same-origin",
    cache: "no-store",
    signal,
  });
  const data = await readResponse<CsrfResponse>(response);
  if (typeof data?.token !== "string" || !data.token.trim()) {
    throw new Error("Missing CSRF token");
  }
  return data.token;
}
