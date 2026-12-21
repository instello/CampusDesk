import {
  ProblemResponseCode,
  ValidationProblemResponseCode,
  type Violation,
} from "./generated/models";

export const ApiErrorCode = {
  ...ProblemResponseCode,
  ...ValidationProblemResponseCode,
} as const;

export type ApiErrorCode = ProblemResponseCode | ValidationProblemResponseCode;

const knownCodes = new Set<string>(Object.values(ApiErrorCode));

function isApiErrorCode(value: unknown): value is ApiErrorCode {
  return typeof value === "string" && knownCodes.has(value);
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code?: ApiErrorCode,
    readonly errors: Violation[] = [],
  ) {
    super(code ?? `Request failed (${status})`);
  }
}

// Both the browser and Next.js receive the same Spring response format.
export async function readResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    throw await readApiError(response);
  }

  // A successful request can have no body, for example a 204 response.
  const body = await response.text();
  return (body ? JSON.parse(body) : undefined) as T;
}

async function readApiError(response: Response): Promise<ApiError> {
  // A proxy can return HTML instead of Spring's JSON. Preserve the HTTP status.
  const problem: unknown = await response.json().catch(() => null);
  if (
    !problem ||
    typeof problem !== "object" ||
    !("code" in problem) ||
    !isApiErrorCode(problem.code)
  ) {
    return new ApiError(response.status);
  }

  if (
    problem.code === ApiErrorCode.VALIDATION_ERROR &&
    "errors" in problem &&
    Array.isArray(problem.errors)
  ) {
    return new ApiError(
      response.status,
      problem.code,
      problem.errors.filter(isViolation),
    );
  }

  return new ApiError(response.status, problem.code);
}

function isViolation(item: unknown): item is Violation {
  return (
    typeof item === "object" &&
    item !== null &&
    "target" in item &&
    typeof item.target === "string" &&
    "type" in item &&
    typeof item.type === "string" &&
    "message" in item &&
    typeof item.message === "string"
  );
}
