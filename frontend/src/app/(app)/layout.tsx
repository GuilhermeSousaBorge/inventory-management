import type { ReactNode } from "react";
import { UserMenu } from "@/features/auth/components/user-menu";

/** Área logada. O proxy.ts já barrou quem não tem sessão. */
export default function AppLayout({ children }: { children: ReactNode }) {
  return (
    <div className="flex min-h-full flex-1 flex-col">
      <header className="flex items-center justify-between border-b px-6 py-3">
        <span className="font-semibold">Easy Inventory</span>
        <UserMenu />
      </header>
      <main className="flex-1 p-6">{children}</main>
    </div>
  );
}
