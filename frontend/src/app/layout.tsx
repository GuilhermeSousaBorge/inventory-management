// Layout raiz: HTML, providers e o container de toasts. Vale para todas as rotas.

import type { Metadata } from "next";
import type { ReactNode } from "react";
import { Toaster } from "@/components/ui/sonner";
import { Providers } from "./providers";
import "./globals.css";

export const metadata: Metadata = {
  title: "Easy Inventory",
  description: "Controle de estoque para pizzarias",
};

export default function RootLayout({
  children,
}: Readonly<{ children: ReactNode }>) {
  return (
    <html lang="pt-BR" className="h-full antialiased">
      <body className="flex min-h-full flex-col">
        <Providers>{children}</Providers>
        {/* embaixo à direita: no topo o aviso cobria o nome do usuário no cabeçalho */}
        <Toaster position="bottom-right" />
      </body>
    </html>
  );
}
