import localFont from "next/font/local";

const dmSans = localFont({
  src: "../../../node_modules/@fontsource-variable/dm-sans/files/dm-sans-latin-wght-normal.woff2",
  weight: "100 1000",
  display: "swap",
});

export const metadata = { title: "CampusDesk | Platform admin" };
export default function Layout({ children }: { children: React.ReactNode }) {
  return <div className={dmSans.className}>{children}</div>;
}
