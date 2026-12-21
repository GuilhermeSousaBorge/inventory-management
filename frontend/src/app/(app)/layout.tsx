import type { ReactNode } from "react";
import { AppNav } from "@/components/app-nav";
import { UserMenu } from "@/features/auth/components/user-menu";

/** Área logada: cabeçalho com o menu e o usuário. O proxy.ts já barrou quem não tem sessão. */
export default function AppLayout({ children }: { children: ReactNode }) {
  return (
    <div className="flex min-h-full flex-1 flex-col">
      <header className="flex flex-wrap items-center justify-between gap-3 border-b px-6 py-3">
        <div className="flex flex-wrap items-center gap-6">
          <span className="font-semibold">Easy Inventory</span>
          <AppNav />
        </div>
        <UserMenu />
      </header>
      <main className="mx-auto w-full max-w-6xl flex-1 p-6">{children}</main>
    </div>
  );
}
