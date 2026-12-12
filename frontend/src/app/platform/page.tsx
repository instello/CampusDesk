import { checkPlatformAccess } from "./auth";
import Dashboard from "./dashboard";
import { SessionRefresh } from "./session-refresh";

export default async function Platform() {
  const access = await checkPlatformAccess("dashboard");
  if (access.state === "error") return access.fallback;
  if (access.state !== "signed-in") return null;
  return (
    <>
      <SessionRefresh />
      <Dashboard key={access.email} email={access.email} />
    </>
  );
}
