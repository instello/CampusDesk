import { expect, test } from "bun:test";
import {
  chooseDestination,
  destinations,
  safeNext,
  signInUrl,
} from "../src/account-routing";

import type { Membership, SessionResponse } from "../src/api/generated/models";

const staff: Membership = {
  campusName: "West College",
  slug: "west",
  role: "STAFF",
};
const student: Membership = {
  campusName: "East College",
  slug: "east",
  role: "STUDENT",
};
const admin = { platformAdmin: true };
const mixed = { ...admin, memberships: [staff] };
const skipLookup = async () => {
  throw new Error("Unexpected request lookup");
};

test("one destination opens directly", async () => {
  expect(
    await chooseDestination(destinations(admin), undefined, skipLookup),
  ).toBe("/platform");
  expect(
    await chooseDestination(
      destinations({ memberships: [student] }),
      undefined,
      skipLookup,
    ),
  ).toBe("/campuses/east");
});

test("a campus without a slug uses its ID, and incomplete memberships are skipped", async () => {
  const account: SessionResponse = {
    memberships: [
      { campusId: "123", campusName: "North College", role: "CAMPUS_ADMIN" },
      { campusName: "South College", role: "STUDENT" },
    ],
  };

  expect(destinations(account)).toEqual([
    { href: "/campuses/123", name: "North College", role: "Campus Admin" },
  ]);
  expect(
    await chooseDestination(destinations(account), undefined, skipLookup),
  ).toBe("/campuses/123");
});

test("multiple destinations include both the platform and campuses", async () => {
  expect(
    await chooseDestination(destinations(mixed), undefined, skipLookup),
  ).toBe("/workspaces");
  const campuses = { memberships: [staff, student] };
  expect(
    await chooseDestination(destinations(campuses), undefined, skipLookup),
  ).toBe("/workspaces");
  expect(destinations(campuses).map((entry) => entry.role)).toEqual([
    "Staff",
    "Student",
  ]);
  expect(destinations(mixed).map((entry) => entry.href)).toEqual([
    "/platform",
    "/campuses/west",
  ]);
});

test("a request without workspace access opens setup, otherwise show getting started", async () => {
  expect(
    await chooseDestination(destinations({}), undefined, async () => true),
  ).toBe("/setup");
  expect(
    await chooseDestination(destinations({}), undefined, async () => false),
  ).toBe("/getting-started");
});

test("explicit setup or protected links take priority over automatic selection", async () => {
  for (const path of [
    "/setup",
    "/platform",
    "/platform/requests/3348d417-2e40-4413-a446-4899a5cd6af0",
    "/campuses/west",
  ]) {
    expect(signInUrl(path)).toBe(`/sign-in?next=${path}`);
    expect(await chooseDestination(destinations(mixed), path, skipLookup)).toBe(
      path,
    );
  }
});

test("invalid, ambiguous and external return paths fall back to the account destination", async () => {
  for (const path of [
    "https://example.org",
    "//example.org",
    "/\\example.org",
    "/sign-in",
    "/setup?next=//example.org",
    "/campuses/../platform",
    "/campuses/%2f",
    "/platform/sign-in",
    ["/setup", "/platform"],
  ]) {
    expect(safeNext(path)).toBeUndefined();
    expect(await chooseDestination(destinations(admin), path, skipLookup)).toBe(
      "/platform",
    );
  }
});

test("a recognized return path skips setup lookup even with no workspace", async () => {
  expect(await chooseDestination([], "/setup", skipLookup)).toBe("/setup");
});

test("removing a membership changes the chooser to a direct link", async () => {
  const before = destinations({ memberships: [student, staff] });
  const after = destinations({ memberships: [student] });
  expect(await chooseDestination(before, undefined, skipLookup)).toBe(
    "/workspaces",
  );
  expect(await chooseDestination(after, undefined, skipLookup)).toBe(
    "/campuses/east",
  );
});
