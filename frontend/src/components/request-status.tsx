import {
  CircleCheck,
  CircleX,
  Clock3,
  MessageCircleQuestion,
} from "lucide-react";
import type { ItemStatus } from "@/api/generated/models";

export const statuses = {
  PENDING_REVIEW: {
    label: "Pending review",
    icon: Clock3,
    style:
      "bg-amber-100 text-amber-900 dark:bg-amber-400/15 dark:text-amber-200",
  },
  NEEDS_INFORMATION: {
    label: "Needs information",
    icon: MessageCircleQuestion,
    style: "bg-blue-100 text-blue-900 dark:bg-blue-400/15 dark:text-blue-200",
  },
  APPROVED: {
    label: "Approved",
    icon: CircleCheck,
    style: "bg-secondary text-secondary-foreground",
  },
  DECLINED: {
    label: "Declined",
    icon: CircleX,
    style: "bg-destructive/10 text-destructive",
  },
} as const;

export function RequestStatus({ status }: { status: ItemStatus }) {
  const { label, icon: Icon, style } = statuses[status];
  return (
    <span
      className={`inline-flex items-center whitespace-nowrap gap-1.5 rounded-full px-3 py-1.5 text-xs font-semibold ${style}`}
    >
      <Icon className="size-3.5" />
      {label}
    </span>
  );
}

export function WorkspaceLink({ url }: { url: string }) {
  if (!/^https?:\/\//i.test(url)) return null;
  return (
    <a
      href={url}
      className="inline-flex items-center rounded-lg bg-primary px-5 h-11 text-sm font-semibold text-primary-foreground hover:opacity-90"
    >
      Open workspace ↗
    </a>
  );
}
