import type { NextConfig } from "next";

// O navegador só chama /api/* no próprio domínio; o Next repassa ao backend.
// Assim os cookies de sessão são first-party (ADR 004).
const apiUrl = process.env.API_INTERNAL_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${apiUrl}/api/:path*` }];
  },
};

export default nextConfig;
