import { redirect } from "next/navigation";
import { Suspense } from "react";
import { signInUrl } from "@/account-routing";
import { session } from "@/api/generated/server";
import { ApiError } from "@/api/request";
import Setup from "./setup";

export const metadata = {
  title: "Set up your campus | CampusDesk",
  description: "Request a campus workspace and track its review.",
};

async function Registration() {
  try {
    const account = await session();
    if (!account.email) throw new Error("Missing account email");
    return <Setup key={account.id} email={account.email} />;
  } catch (error) {
    if (error instanceof ApiError && error.status === 401)
      redirect(signInUrl("/setup"));
    return (
      <p role="alert">Unable to check your session. Please reload the page.</p>
    );
  }
}
export default function Page() {
  return (
    <Suspense fallback={<p>Checking your session…</p>}>
      <Registration />
    </Suspense>
  );
}
