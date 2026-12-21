import { z } from "zod";
import type { ListStudentsStatus } from "@/api/generated/models";
import { ApiError } from "@/api/request";

export const studentSchema = z.object({
  fullName: z.string().trim().min(1, "Enter the student’s full name.").max(255),
  usn: z.string().trim().min(1, "Enter the student’s USN.").max(255),
  email: z
    .string()
    .trim()
    .max(254)
    .pipe(z.email("Enter a valid sign-in email.")),
});

type StudentField = keyof z.infer<typeof studentSchema>;
export type StudentErrors = Partial<Record<StudentField, string[]>>;

export const studentFields = [
  ["fullName", "Full name"],
  ["usn", "USN"],
  ["email", "Email address"],
] as const satisfies ReadonlyArray<readonly [StudentField, string]>;

export function validateStudent(form: FormData) {
  const result = studentSchema.safeParse(Object.fromEntries(form));
  if (!result.success)
    return { errors: z.flattenError(result.error).fieldErrors };
  return { data: result.data };
}

// Use the same field names for browser validation and Spring's violation targets.
export function studentFieldErrors(error: unknown): StudentErrors {
  const errors: StudentErrors = {};
  if (!(error instanceof ApiError)) return errors;
  for (const [name] of studentFields) {
    const violation = error.errors.find((item) => item.target === name);
    if (violation) errors[name] = [violation.message];
  }
  return errors;
}

// Deactivation removes a row from Active, but the row stays visible in All.
export function pageAfterDeactivation(
  page: number,
  status: ListStudentsStatus | undefined,
  rowCount: number,
) {
  if (status === "ACTIVE" && page > 0 && rowCount === 1) return page - 1;
  return page;
}
