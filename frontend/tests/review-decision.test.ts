import { expect, test } from "bun:test";
import { reviewDecision } from "../src/app/platform/review-decision";

test("approval never sends a previous question or decline reason", () => {
  expect(reviewDecision("APPROVE", "old text")).toStrictEqual({
    decision: "APPROVE",
  });
});

test("questions and decline reasons use distinct request fields", () => {
  expect(
    reviewDecision("REQUEST_INFORMATION", " Which department? "),
  ).toStrictEqual({
    decision: "REQUEST_INFORMATION",
    question: "Which department?",
  });
  expect(reviewDecision("DECLINE", " Already registered ")).toStrictEqual({
    decision: "DECLINE",
    reason: "Already registered",
  });
});

test("a blank message cannot be sent as a question or decline reason", () => {
  expect(reviewDecision("REQUEST_INFORMATION", "  ")).toBeUndefined();
  expect(reviewDecision("DECLINE", "")).toBeUndefined();
});
