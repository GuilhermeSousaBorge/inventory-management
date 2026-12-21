// Rota /compras (só admin e gerente; o menu esconde e a API responde 403 aos demais).

import { PurchasesPage } from "@/features/purchases/components/purchases-page";

export default function Page() {
  return <PurchasesPage />;
}
