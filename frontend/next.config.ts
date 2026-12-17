import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  async rewrites() {
    const backend = process.env.BACKEND_URL ?? "http://127.0.0.1:8080";
    return [
      { source: "/api/auth/:path*", destination: `${backend}/api/auth/:path*` },
      {
        source: "/api/campuses/:path*",
        destination: `${backend}/api/campuses/:path*`,
      },
      { source: "/api/csrf", destination: `${backend}/api/csrf` },
      {
        source: "/api/campus-access/:path*",
        destination: `${backend}/api/campus-access/:path*`,
      },
      {
        source: "/api/platform/:path*",
        destination: `${backend}/api/platform/:path*`,
      },
    ];
  },
  experimental: {
    agentFeedback: true,
  },
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
