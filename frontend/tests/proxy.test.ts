import { expect, test } from "bun:test";
import { NextRequest } from "next/server";
import { proxy } from "../src/proxy";

const origin = "http://localhost:3000";

test("signed-out navigation preserves only the recognized path", () => {
  const request = new NextRequest(`${origin}/campuses/east?next=/setup`);
  const response = proxy(request);
  expect(response.status).toBe(307);
  expect(response.headers.get("location")).toBe(
    `${origin}/sign-in?next=/campuses/east`,
  );
  expect(response.headers.get("cache-control")).toContain("no-store");
});

test("the page still checks any supplied session and handles unknown paths", () => {
  for (const request of [
    new NextRequest(`${origin}/workspaces`, {
      headers: { cookie: "session=unverified" },
    }),
    new NextRequest(`${origin}/platform/requests/invalid`),
    new NextRequest(`${origin}/sign-in`),
    new NextRequest(`${origin}/setup`, { method: "POST" }),
  ]) {
    expect(proxy(request).headers.get("location")).toBeNull();
  }
});
