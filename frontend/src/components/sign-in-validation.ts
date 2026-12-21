import { z } from "zod";
import { ApiError, ApiErrorCode } from "@/api/request";

export const emailSchema = z.object({
  email: z
    .string()
    .trim()
    .pipe(z.email("Enter a valid email address.").max(254)),
});
// Keep the code as text so a leading zero survives submission.
export const codeSchema = z.object({
  code: z
    .string()
    .regex(/^\d{6}$/, "Enter all six digits of your verification code."),
});

export function signInError(error: unknown, action: "send" | "verify") {
  const code = error instanceof ApiError ? error.code : undefined;
  if (action === "verify" && code === ApiErrorCode.UNAUTHORIZED) {
    return "Invalid or expired code. Try again or request a new code.";
  }
  if (code === ApiErrorCode.FORBIDDEN) {
    return "The request could not be verified. Please try again.";
  }
  if (
    code === ApiErrorCode.VALIDATION_ERROR ||
    code === ApiErrorCode.BAD_REQUEST
  ) {
    return "Check your email address and verification code.";
  }
  return "Unable to complete sign-in. Please try again.";
}
