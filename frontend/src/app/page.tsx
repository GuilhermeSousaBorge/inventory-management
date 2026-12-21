import { redirect } from "next/navigation";

// A raiz não tem tela própria: o proxy.ts já mandou para /login quem não tem sessão.
export default function RootPage() {
  redirect("/inicio");
}
