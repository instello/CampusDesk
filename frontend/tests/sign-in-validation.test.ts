import { expect, test } from "bun:test";
import { ApiError, ApiErrorCode } from "../src/api/request";
import {
  codeSchema,
  emailSchema,
  signInError,
} from "../src/components/sign-in-validation";

test("email validation ignores surrounding spaces and rejects malformed addresses", () => {
  expect(emailSchema.parse({ email: " student@example.org " }).email).toBe(
    "student@example.org",
  );
  expect(emailSchema.safeParse({ email: "student@" }).success).toBe(false);
});

test("a code is exactly six digits, including any leading zeros", () => {
  expect(codeSchema.parse({ code: "001234" }).code).toBe("001234");
  for (const code of ["", "12345", "1234567", "12345a", 123456]) {
    expect(codeSchema.safeParse({ code }).success).toBe(false);
  }
});

test("only verification can report an invalid or expired code", () => {
  const error = new ApiError(401, ApiErrorCode.UNAUTHORIZED);
  expect(signInError(error, "verify")).toContain("Invalid or expired code");
  expect(signInError(error, "send")).toBe(
    "Unable to complete sign-in. Please try again.",
  );
});
