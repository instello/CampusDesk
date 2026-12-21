[Project flows](README.md) · [Course guide](../../frontend/docs/course/README.md) · Sessions 4, 5 and 7 · [Student access requirements](../specifications/04-student-access.md)

# Add a student and follow the change through the list

A Campus Admin is viewing **Inactive** students and adds a student. Why does the list switch to **All**? Follow the click through the form, the API and the next list request.

## 1. Read the dialog state

[Source · `frontend/src/components/students.tsx` · lines 46–49](../../frontend/src/components/students.tsx#L46-L49)

```tsx
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<ListStudentsStatus>();
  const [dialog, setDialog] = useState<"add" | StudentView>();
  const [errors, setErrors] = useState<StudentErrors>({});
```

| Value of dialog | What the user sees |
| --- | --- |
| undefined | The list without a dialog |
| The string “add” | A blank student form |
| A StudentView object | A confirmation showing that student's name and USN |

The selection identifies the student for deactivation. The separate campus prop identifies the workspace.

## 2. Validate before sending

[Source · `frontend/src/components/students.tsx` · lines 75–88](../../frontend/src/components/students.tsx#L75-L88)

```tsx
  function addStudent(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (pending) return;
    create.reset();
    const result = validateStudent(new FormData(event.currentTarget));
    if (result.errors) {
      setErrors(result.errors);
      return;
    }
    setErrors({});
    create.mutate(
      { campus, data: result.data },
      {
        onError: (error) => setErrors(studentFieldErrors(error)),
```

The browser gathers the three inputs into FormData. [validateStudent](../../frontend/src/components/student-form.ts#L24-L29) trims them and checks the schema. The early return prevents an invalid form from reaching Spring.

| Try this | Where it stops | What to look for |
| --- | --- | --- |
| Enter a blank name | Browser validation | A message under Full name and no POST |
| Receive a field violation from Spring | [studentFieldErrors](../../frontend/src/components/student-form.ts#L32-L40) | The violation target selects the input |
| Reuse a USN in the same campus | [StudentService.create](../../backend/src/main/java/in/campus/desk/backend/module/campus/service/StudentService.java#L55-L72) | HTTP 409 and a form-level conflict message |

## 3. Refresh after a successful write

[Source · `frontend/src/components/students.tsx` · lines 89–97](../../frontend/src/components/students.tsx#L89-L97)

```tsx
        onSuccess: () => {
          // A newly active student would be hidden by the Inactive filter.
          setStatus(undefined);
          setPage(0);
          closeAndRefreshList();
        },
      },
    );
  }
```

After creation the student is active. The Inactive filter would hide that student, so the screen selects All and returns to the first page. React counts pages from zero. The page label shown to the user starts at one.

[Source · `frontend/src/components/students.tsx` · lines 67–73](../../frontend/src/components/students.tsx#L67-L73)

```tsx
  function closeAndRefreshList() {
    close();
    // Omitting page and status marks all matching lists stale for this campus.
    void client.invalidateQueries({
      queryKey: getListStudentsQueryKey(campus),
    });
  }
```

Compare this key with [the generated query key](../../frontend/src/api/generated/platform.ts#L531-L537). The campus prefix matches lists for this campus regardless of page or filter. Invalidation marks matching results stale. The active list can then fetch current data.

## 4. Deactivate a membership

[deactivateStudent](../../frontend/src/components/students.tsx#L99-L111) sends a PATCH with active set to false. Spring first checks that the caller administers this campus and that the student belongs to it.

[Source · `backend/src/main/java/in/campus/desk/backend/module/campus/service/StudentService.java` · lines 74–81](../../backend/src/main/java/in/campus/desk/backend/module/campus/service/StudentService.java#L74-L81)

```java
    public void deactivate(String email, String key, UUID id) {
        var campus = requireAdmin(email, key);
        var student = students.findByIdAndMemberCampusId(id, campus.getId())
                .filter(s -> s.getMember().getRole() == CampusMember.Role.STUDENT)
                .orElseThrow(() -> new ApiProblemException(HttpStatus.NOT_FOUND,
                        ProblemCode.RESOURCE_NOT_FOUND, "Student not found."));
        student.getMember().setActive(false);
    }
```

The account remains available for other campuses. On the current screen, a deactivated student disappears from Active but stays in All.

[Source · `frontend/src/components/student-form.ts` · lines 42–50](../../frontend/src/components/student-form.ts#L42-L50)

```ts
// Deactivation removes a row from Active, but the row stays visible in All.
export function pageAfterDeactivation(
  page: number,
  status: ListStudentsStatus | undefined,
  rowCount: number,
) {
  if (status === "ACTIVE" && page > 0 && rowCount === 1) return page - 1;
  return page;
}
```

## Try it yourself

There are 11 active students and 10 rows per page. On page 2, deactivate the only visible student. Predict the next page with Active selected. Repeat the prediction with All selected. Check the cases in [student-form.test.ts](../../frontend/tests/student-form.test.ts) by running `bun test tests/student-form.test.ts` from frontend.

<details>
<summary>Trainer check</summary>

Active returns to page 1 because its second page lost its only row. All stays on page 2 because the student still exists. Ask why the first page can never move backwards and where Spring checks campus ownership.

</details>

[Previous · Campus review](campus-review.md) · [Next · Ticket creation and resolution](tickets.md)
