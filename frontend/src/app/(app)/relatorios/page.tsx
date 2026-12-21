// Rota /relatorios (admin e gerente; o menu esconde dos outros e a API responde 403).

import { ReportsPage } from "@/features/reports/components/reports-page";

export default function Page() {
  return <ReportsPage />;
}
