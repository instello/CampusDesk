import { notFound } from "next/navigation";
import { checkPlatformAccess } from "../../auth";
import { SessionRefresh } from "../../session-refresh";
import Review from "./review";

export default async function ReviewPage({
  params,
}: {
  params: Promise<{ request: string }>;
}) {
  const access = await checkPlatformAccess("dashboard");
  if (access.state === "error") return access.fallback;
  if (access.state !== "signed-in") return null;
  const { request } = await params;
  if (!/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(request)) notFound();
  return (
    <>
      <SessionRefresh />
      <Review key={request} email={access.email} id={request} />
    </>
  );
}
