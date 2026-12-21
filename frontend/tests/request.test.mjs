import { expect, test } from "bun:test";
import { readResponse } from "../src/api/request";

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
