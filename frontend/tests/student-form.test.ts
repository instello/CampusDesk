import { expect, test } from "bun:test";
import { ApiError, ApiErrorCode } from "../src/api/request";
import {
  pageAfterDeactivation,
  studentFieldErrors,
  validateStudent,
} from "../src/components/student-form";

test("student validation trims the three fields and excludes unrelated form data", () => {
  const form = new FormData();
  form.set("fullName", "  Sam Lee ");
  form.set("usn", " E101 ");
  form.set("email", " sam@example.edu ");
  form.set("campus", "other");
  expect(validateStudent(form)).toEqual({
    data: {
      fullName: "Sam Lee",
      usn: "E101",
      email: "sam@example.edu",
    },
  });
});

test("blank names and malformed addresses produce field errors instead of a payload", () => {
  const form = new FormData();
  form.set("fullName", "   ");
  form.set("usn", "E101");
  form.set("email", "sam@");
  const result = validateStudent(form);
  expect(result.data).toBeUndefined();
  expect(result.errors?.fullName).toContain("Enter the student’s full name.");
  expect(result.errors?.email).toContain("Enter a valid sign-in email.");
  expect(result.errors?.usn).toBeUndefined();
});

test("Spring violations map to known inputs and conflicts stay at form level", () => {
  const error = new ApiError(400, ApiErrorCode.VALIDATION_ERROR, [
    { target: "email", type: "Email", message: "Invalid address" },
    { target: "campus", type: "Size", message: "Unknown field" },
  ]);
  expect(studentFieldErrors(error)).toEqual({ email: ["Invalid address"] });
  expect(studentFieldErrors(new ApiError(409))).toEqual({});
});

test("only removing the last visible Active row moves back a page", () => {
  expect(pageAfterDeactivation(1, "ACTIVE", 1)).toBe(0);
  expect(pageAfterDeactivation(0, "ACTIVE", 1)).toBe(0);
  expect(pageAfterDeactivation(1, "ACTIVE", 2)).toBe(1);
  expect(pageAfterDeactivation(1, undefined, 1)).toBe(1);
});
