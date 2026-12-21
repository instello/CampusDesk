"use client";

import { useQueryClient } from "@tanstack/react-query";
import { Plus, UsersRound } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import type { ListStudentsStatus, StudentView } from "@/api/generated/models";
import {
  getListStudentsQueryKey,
  useCreateStudent,
  useDeactivateStudent,
  useListStudents,
} from "@/api/generated/platform";
import { ApiError } from "@/api/request";
import { Button } from "./ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "./ui/dialog";
import { Input } from "./ui/input";

const schema = z.object({
  fullName: z.string().trim().min(1, "Enter the student’s full name.").max(255),
  usn: z.string().trim().min(1, "Enter the student’s USN.").max(255),
  email: z
    .string()
    .trim()
    .max(254)
    .pipe(z.email("Enter a valid sign-in email.")),
});
const fields = [
  ["fullName", "Full name"],
  ["usn", "USN"],
  ["email", "Email address"],
] as const;

function errorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.status === 409)
      return "This USN or email is already in use at this campus. Check both before trying again.";
    if (error.status === 401 || error.status === 403)
      return "Reload this page to check your Campus Admin access.";
    if (error.status === 400) return "Check the student details and try again.";
  }
  return "Couldn’t complete the request. Please try again.";
}

const size = 10;

export function Students({ campus }: { campus: string }) {
  const client = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<ListStudentsStatus>();
  const [dialog, setDialog] = useState<"add" | StudentView>();
  const [errors, setErrors] = useState<
    Partial<Record<keyof z.infer<typeof schema>, string[]>>
  >({});
  const list = useListStudents(
    campus,
    { page, size, status },
    { query: { retry: false, gcTime: 0 } },
  );
  const create = useCreateStudent();
  const deactivate = useDeactivateStudent();
  const pending = create.isPending || deactivate.isPending;
  const total = list.data?.total ?? 0;

  function close() {
    setDialog(undefined);
    setErrors({});
    create.reset();
    deactivate.reset();
  }

  function refresh() {
    close();
    void client.invalidateQueries({
      queryKey: getListStudentsQueryKey(campus),
    });
  }

  return (
    <section className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-2xl font-semibold tracking-tight">Students</h2>
        <Button size="lg" onClick={() => setDialog("add")}>
          <Plus /> Add student
        </Button>
      </div>
      <div className="overflow-hidden rounded-xl border bg-card shadow-xs">
        <div className="flex items-center justify-between border-b px-4 sm:px-6">
          <div className="flex gap-4 sm:gap-6">
            {([undefined, "ACTIVE", "INACTIVE"] as const).map((value) => (
              <Button
                key={value ?? "all"}
                size="sm"
                aria-pressed={status === value}
                variant="ghost"
                className="h-13 rounded-none border-0 border-b-2 px-0 text-sm text-muted-foreground hover:bg-transparent aria-pressed:border-primary aria-pressed:text-primary"
                onClick={() => {
                  setStatus(value);
                  setPage(0);
                }}
              >
                {value === "ACTIVE"
                  ? "Active"
                  : value === "INACTIVE"
                    ? "Inactive"
                    : "All"}
              </Button>
            ))}
          </div>
          {list.isSuccess && (
            <span className="text-xs tabular-nums text-muted-foreground sm:text-sm">
              {total} {total === 1 ? "student" : "students"}
            </span>
          )}
        </div>
        {list.isPending ? (
          <output className="block p-8 text-center text-sm">
            Loading students…
          </output>
        ) : list.isError ? (
          <div role="alert" className="p-8 text-center">
            {errorMessage(list.error)}{" "}
            <Button variant="link" onClick={() => list.refetch()}>
              Retry
            </Button>
          </div>
        ) : (
          <>
            {!list.data.items?.length && (
              <div className="px-5 py-16 text-center">
                <UsersRound className="mx-auto mb-4 size-8 text-primary" />
                <p className="font-medium">
                  {status ? "No students match this filter" : "No students yet"}
                </p>
                <p className="mt-1 text-sm text-muted-foreground">
                  {status
                    ? "Select All to see the full list."
                    : "Add a student to give them access to this campus."}
                </p>
              </div>
            )}
            {!!list.data.items?.length && (
              <div
                aria-hidden="true"
                className="hidden grid-cols-[1.4fr_1fr_1.6fr_6rem_6rem] gap-4 border-b bg-muted/60 px-6 py-3 text-xs font-medium text-muted-foreground md:grid"
              >
                <span>Student</span>
                <span>USN</span>
                <span>Email address</span>
                <span>Status</span>
                <span className="text-right">Actions</span>
              </div>
            )}
            <ul className="divide-y">
              {list.data.items?.map((student) => (
                <li
                  key={student.id}
                  className="grid grid-cols-[1fr_auto] items-center gap-x-2 gap-y-1 px-4 py-4 text-sm hover:bg-muted/40 md:grid-cols-[1.4fr_1fr_1.6fr_6rem_6rem] md:gap-4 md:px-6"
                >
                  <div className="flex items-center gap-3 font-medium">
                    <span
                      aria-hidden="true"
                      className="hidden size-9 shrink-0 place-items-center rounded-full bg-secondary text-xs font-semibold text-secondary-foreground lg:grid"
                    >
                      {student.fullName
                        ?.split(/\s+/)
                        .slice(0, 2)
                        .map((part) => part[0])
                        .join("")
                        .toUpperCase()}
                    </span>
                    <span>{student.fullName}</span>
                  </div>
                  <span className="text-xs tabular-nums text-muted-foreground md:text-sm">
                    <span className="sr-only">USN </span>
                    {student.usn}
                  </span>
                  <span className="col-start-1 text-muted-foreground md:col-auto">
                    {student.email}
                  </span>
                  <span
                    className="col-start-2 row-start-1 inline-flex items-center gap-1.5 justify-self-end rounded-full bg-muted px-2.5 py-1 text-xs font-medium text-muted-foreground data-[active=true]:bg-secondary data-[active=true]:text-secondary-foreground md:col-auto md:row-auto md:justify-self-start"
                    data-active={student.status === "ACTIVE"}
                  >
                    <span className="size-1.5 rounded-full bg-current" />
                    {student.status === "ACTIVE" ? "Active" : "Inactive"}
                  </span>
                  {student.status === "ACTIVE" && (
                    <Button
                      variant="ghost"
                      size="sm"
                      className="col-start-2 row-span-2 row-start-2 justify-self-end text-muted-foreground hover:bg-destructive/10 hover:text-destructive md:col-auto md:row-auto"
                      aria-label={`Deactivate ${student.fullName}`}
                      onClick={() => setDialog(student)}
                    >
                      Deactivate
                    </Button>
                  )}
                </li>
              ))}
            </ul>
            {(page > 0 || total > size) && (
              <div className="flex items-center justify-between border-t p-4 text-sm">
                <Button
                  variant="outline"
                  disabled={!page}
                  onClick={() => setPage(page - 1)}
                >
                  Previous
                </Button>
                Page {page + 1} of {Math.ceil(total / size)}
                <Button
                  variant="outline"
                  disabled={(page + 1) * size >= total}
                  onClick={() => setPage(page + 1)}
                >
                  Next
                </Button>
              </div>
            )}
          </>
        )}
      </div>
      <Dialog
        open={!!dialog}
        onOpenChange={(open) => {
          if (!open && !pending) close();
        }}
      >
        <DialogContent showCloseButton={!pending}>
          {dialog === "add" ? (
            <form
              className="grid gap-4"
              noValidate
              onSubmit={(event) => {
                event.preventDefault();
                if (pending) return;
                create.reset();
                const result = schema.safeParse(
                  Object.fromEntries(new FormData(event.currentTarget)),
                );
                if (!result.success)
                  return setErrors(z.flattenError(result.error).fieldErrors);
                setErrors({});
                create.mutate(
                  { campus, data: result.data },
                  {
                    onError: (error) => {
                      if (!(error instanceof ApiError)) return;
                      const fieldErrors: typeof errors = {};
                      for (const [name] of fields) {
                        const violation = error.errors.find(
                          (item) => item.target === name,
                        );
                        if (violation) fieldErrors[name] = [violation.message];
                      }
                      setErrors(fieldErrors);
                    },
                    onSuccess: () => {
                      setStatus(undefined);
                      setPage(0);
                      refresh();
                    },
                  },
                );
              }}
            >
              <DialogHeader>
                <DialogTitle>Add student</DialogTitle>
                <DialogDescription>
                  The student can request a sign-in code at this email as soon
                  as you save.
                </DialogDescription>
              </DialogHeader>
              {fields.map(([name, label]) => (
                <label htmlFor={name} key={name} className="grid gap-1.5">
                  {label}
                  <Input
                    id={name}
                    name={name}
                    required
                    disabled={pending}
                    type={name === "email" ? "email" : "text"}
                    aria-invalid={!!errors[name]}
                    aria-describedby={
                      errors[name] ? `${name}-error` : undefined
                    }
                  />
                  {errors[name] && (
                    <span
                      id={`${name}-error`}
                      role="alert"
                      className="text-destructive"
                    >
                      {errors[name][0]}
                    </span>
                  )}
                </label>
              ))}
              {create.isError && (
                <p role="alert">{errorMessage(create.error)}</p>
              )}
              <Button type="submit" disabled={pending}>
                {pending ? "Adding…" : "Add student"}
              </Button>
            </form>
          ) : (
            dialog && (
              <>
                <DialogHeader>
                  <DialogTitle>Deactivate student?</DialogTitle>
                  <DialogDescription className="wrap-anywhere">
                    {dialog.fullName} ({dialog.usn}) will immediately lose
                    access to this campus.
                  </DialogDescription>
                </DialogHeader>
                {deactivate.isError && (
                  <p role="alert">{errorMessage(deactivate.error)}</p>
                )}
                <div className="flex justify-end gap-2">
                  <Button variant="outline" disabled={pending} onClick={close}>
                    Cancel
                  </Button>
                  <Button
                    variant="destructive"
                    disabled={pending}
                    onClick={() => {
                      if (!dialog.id) return;
                      deactivate.mutate(
                        { campus, student: dialog.id, data: { active: false } },
                        {
                          onSuccess: () => {
                            if (
                              status === "ACTIVE" &&
                              page &&
                              list.data?.items?.length === 1
                            )
                              setPage(page - 1);
                            refresh();
                          },
                        },
                      );
                    }}
                  >
                    {pending ? "Deactivating…" : "Deactivate"}
                  </Button>
                </div>
              </>
            )
          )}
        </DialogContent>
      </Dialog>
    </section>
  );
}
