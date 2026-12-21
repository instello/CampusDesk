import { afterEach, expect, test } from "bun:test";
import { apiRequest, readResponse } from "../src/api/request";

const originalFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = originalFetch;
});

function mockFetch(handler: (url: string, options: RequestInit) => Response) {
  // Bun adds a preconnect method to fetch. Keep it when replacing the request handler.
  globalThis.fetch = Object.assign(
    async (url: RequestInfo | URL, options: RequestInit = {}) =>
      handler(String(url), options),
    { preconnect: originalFetch.preconnect },
  );
}

test("student validation errors preserve field messages", async () => {
  const email = { target: "email", type: "Email", message: "Invalid email" };
  const response = Response.json(
    { code: "VALIDATION_ERROR", errors: [email, null, {}] },
    { status: 400 },
  );
  await expect(readResponse(response)).rejects.toMatchObject({
    status: 400,
    code: "VALIDATION_ERROR",
    errors: [email],
  });
});

test("GET reads JSON directly and sends same-origin credentials", async () => {
  mockFetch((url, options) => {
    expect(url).toBe("/api/auth/session");
    expect(options.credentials).toBe("same-origin");
    expect(options.cache).toBe("no-store");
    return Response.json({ email: "student@example.org" });
  });
  expect(await apiRequest("/api/auth/session")).toEqual({
    email: "student@example.org",
  });
});

test("each write requests a token first and preserves the caller's headers and body", async () => {
  const calls: [string, string][] = [];
  const signal = new AbortController().signal;
  mockFetch((url, options) => {
    calls.push([url, options.method ?? "GET"]);
    expect(options.signal).toBe(signal);
    expect(options.credentials).toBe("same-origin");
    if (url === "/api/csrf") return Response.json({ token: "example-token" });
    const headers = new Headers(options.headers);
    expect(headers.get("X-XSRF-TOKEN")).toBe("example-token");
    expect(headers.get("Content-Type")).toBe("application/json");
    expect(options.body).toBe("{}");
    return new Response(null, { status: 204 });
  });
  for (const method of ["POST", "PATCH", "PUT", "DELETE", "post"]) {
    const result = await apiRequest("/api/example", {
      method,
      signal,
      headers: { "Content-Type": "application/json" },
      body: "{}",
    });
    expect(result).toBeUndefined();
    expect(calls.splice(0)).toEqual([
      ["/api/csrf", "GET"],
      ["/api/example", method],
    ]);
  }
});

test("a missing or rejected CSRF token stops the write", async () => {
  const calls: string[] = [];
  for (const response of [
    Response.json({}),
    Response.json({ code: "FORBIDDEN" }, { status: 403 }),
  ]) {
    mockFetch((url) => {
      calls.push(url);
      return response;
    });
    await expect(
      apiRequest("/api/auth/code", { method: "POST" }),
    ).rejects.toThrow(response.ok ? "Missing CSRF token" : "FORBIDDEN");
  }
  expect(calls).toEqual(["/api/csrf", "/api/csrf"]);
});

test("unrecognized errors preserve the HTTP status without exposing raw content", async () => {
  for (const body of ["<html>Bad gateway</html>", '{"code":"UNKNOWN"}']) {
    await expect(
      readResponse(new Response(body, { status: 502 })),
    ).rejects.toMatchObject({ status: 502, code: undefined, errors: [] });
  }
});
