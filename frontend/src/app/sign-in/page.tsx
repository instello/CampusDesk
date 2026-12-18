import AccountEntry from "@/components/account-entry";
export const metadata = { title: "Sign in | CampusDesk" };
export default function Page({
  searchParams,
}: {
  searchParams: Promise<{ next?: string | string[] }>;
}) {
  return <AccountEntry page="/sign-in" searchParams={searchParams} />;
}
