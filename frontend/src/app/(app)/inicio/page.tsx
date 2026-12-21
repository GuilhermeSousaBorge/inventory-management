// Página inicial da área logada: o painel de alertas de estoque (F4), que todo perfil vê
// nas suas unidades.

import { PageHeader } from "@/components/resource/page-header";
import { StockAlertsPanel } from "@/features/alerts/components/stock-alerts-panel";

export default function HomePage() {
  return (
    <section className="space-y-6">
      <PageHeader
        title="Início"
        description="O que precisa de atenção no estoque das suas unidades."
      />
      <StockAlertsPanel />
    </section>
  );
}
