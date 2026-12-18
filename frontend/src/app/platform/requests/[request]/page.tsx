import { notFound } from "next/navigation";
import { checkPlatformAccess } from "../../auth";
import { SessionRefresh } from "../../session-refresh";
import Review from "./review";

export default async function ReviewPage({
  params,
}: {
  params: Promise<{ request: string }>;
}) {
  const { request } = await params;
  if (!/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(request)) notFound();
  const access = await checkPlatformAccess(`/platform/requests/${request}`);
  if (access.state === "error") return access.fallback;
  if (access.state !== "signed-in") return null;
  return (
    <>
      <SessionRefresh />
      <Review key={request} email={access.email} id={request} />
    </>
  );
}
