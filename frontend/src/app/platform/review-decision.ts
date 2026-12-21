import type {
  DecisionRequest,
  DecisionRequestDecision,
} from "@/api/generated/models";

// Only the fields required by the chosen action belong in the request.
export function reviewDecision(
  decision: DecisionRequestDecision,
  text: string,
): DecisionRequest | undefined {
  if (decision === "APPROVE") return { decision };
  const message = text.trim();
  if (!message) return undefined;
  if (decision === "DECLINE") return { decision, reason: message };
  return { decision, question: message };
}
