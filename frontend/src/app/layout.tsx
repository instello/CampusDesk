import { GeistSans } from "geist/font/sans";
import { Providers } from "./providers";
import "./globals.css";
export const metadata = {
  title: "CampusDesk | Student help desk",
  description: "Submit and track campus support tickets.",
};
export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html
      suppressHydrationWarning
      lang="en"
      className={`${GeistSans.variable} antialiased`}
    >
      <body>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
