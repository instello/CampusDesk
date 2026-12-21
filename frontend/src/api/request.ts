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

export async function apiRequest<T>(
  url: string,
  options: RequestInit = {},
): Promise<T> {
  const headers = new Headers(options.headers);
  if (
    options.method === "POST" ||
    options.method === "PATCH" ||
    options.method === "PUT"
  ) {
    const { token } = await apiRequest<{ token: string }>("/api/csrf", {
      signal: options.signal,
    });
    headers.set("X-XSRF-TOKEN", token);
  }
  const response = await fetch(url, {
    ...options,
    headers,
    credentials: "same-origin",
    cache: "no-store",
  });
  return readResponse<T>(response);
}

export async function readResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const problem: unknown = await response.json().catch(() => null);
    const code =
      problem &&
      typeof problem === "object" &&
      "code" in problem &&
      isApiErrorCode(problem.code)
        ? problem.code
        : undefined;
    const errors =
      code === ApiErrorCode.VALIDATION_ERROR &&
      problem &&
      typeof problem === "object" &&
      "errors" in problem &&
      Array.isArray(problem.errors)
        ? problem.errors.filter(
            (item): item is Violation =>
              typeof item?.target === "string" &&
              typeof item.type === "string" &&
              typeof item.message === "string",
          )
        : [];
    throw new ApiError(response.status, code, errors);
  }
  const body = await response.text();
  return (body ? JSON.parse(body) : undefined) as T;
}
