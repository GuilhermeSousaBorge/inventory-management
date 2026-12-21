// Tela de relatórios: cada aba busca só o seu relatório e mostra os totais e o aviso
// de custo incompleto. A API é substituída por spies.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { measureUnitsApi } from "@/features/ingredients/api";
import { reportsApi } from "@/features/reports/api";
import { ReportsPage } from "@/features/reports/components/reports-page";
import { unitsApi } from "@/features/units/api";

function renderPage() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <ReportsPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.restoreAllMocks();
  vi.spyOn(unitsApi, "list").mockResolvedValue({
    content: [{ id: "unit-1", name: "Centro", address: null, active: true }],
    page: 0,
    size: 100,
    totalElements: 1,
    totalPages: 1,
  });
  vi.spyOn(measureUnitsApi, "list").mockResolvedValue([
    {
      code: "G",
      symbol: "g",
      label: "Grama",
      dimension: "MASS",
      base: "G",
      factorToBase: 1,
    },
  ]);
  vi.spyOn(reportsApi, "consumption").mockResolvedValue({
    from: "2026-11-22",
    to: "2026-12-21",
    unit: null,
    totalCostCents: 1909,
    missingCost: true,
    lines: [
      {
        ingredient: { id: "i1", name: "Farinha" },
        measureUnit: "G",
        quantity: 600,
        costCents: 1909,
      },
      {
        ingredient: { id: "i2", name: "Mussarela" },
        measureUnit: "G",
        quantity: 400,
        costCents: null,
      },
    ],
  });
  vi.spyOn(reportsApi, "sales").mockResolvedValue({
    from: "2026-11-22",
    to: "2026-12-21",
    unit: null,
    completedOrders: 2,
    revenueCents: 15000,
    averageTicketCents: 7500,
    lines: [],
  });
});

describe("ReportsPage", () => {
  it("abre no consumo, com custo e aviso de total incompleto", async () => {
    renderPage();

    expect(await screen.findByText("Farinha")).toBeInTheDocument();
    // a medida chega numa segunda chamada; até lá a tela mostra o código (G)
    expect(await screen.findByText("600 g")).toBeInTheDocument();
    expect(screen.getAllByText(/R\$\s19,09/)).toHaveLength(2);
    expect(screen.getByText("—")).toBeInTheDocument();
    expect(screen.getByText(/Total incompleto/)).toBeInTheDocument();
    expect(
      screen.getByText(/Todas as unidades, de 22\/11\/2026/),
    ).toBeInTheDocument();
    expect(reportsApi.sales).not.toHaveBeenCalled();
  });

  it("a aba de vendas busca o relatório de vendas", async () => {
    renderPage();
    await userEvent.click(screen.getByRole("tab", { name: "Vendas" }));

    expect(await screen.findByText(/R\$\s75,00/)).toBeInTheDocument();
    expect(screen.getByText("Pedidos concluídos")).toBeInTheDocument();
    expect(reportsApi.sales).toHaveBeenCalledWith(
      expect.objectContaining({ unitId: "" }),
    );
  });
});
