// Painel de alertas do Início: motivo de cada alerta e a mensagem de "tudo em dia".

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { alertsApi } from "@/features/alerts/api";
import { StockAlertsPanel } from "@/features/alerts/components/stock-alerts-panel";
import { measureUnitsApi } from "@/features/ingredients/api";

function renderPanel() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <StockAlertsPanel />
    </QueryClientProvider>,
  );
}

const page = { page: 0, size: 10, totalPages: 1 };

beforeEach(() => {
  vi.restoreAllMocks();
  vi.spyOn(measureUnitsApi, "list").mockResolvedValue([
    {
      code: "KG",
      symbol: "kg",
      label: "Quilograma",
      dimension: "MASS",
      base: "G",
      factorToBase: 1000,
    },
  ]);
});

describe("StockAlertsPanel", () => {
  it("mostra negativos e abaixo do mínimo com o motivo", async () => {
    vi.spyOn(alertsApi, "summary").mockResolvedValue({
      belowMinimum: 1,
      needsAdjustment: 1,
      total: 2,
    });
    vi.spyOn(alertsApi, "list").mockResolvedValue({
      ...page,
      totalElements: 2,
      content: [
        {
          unit: { id: "u1", name: "Centro" },
          ingredient: { id: "i1", name: "Mussarela" },
          measureUnit: "KG",
          quantity: -0.2,
          minimumQuantity: null,
          kind: "NEEDS_ADJUSTMENT",
        },
        {
          unit: { id: "u1", name: "Centro" },
          ingredient: { id: "i2", name: "Farinha" },
          measureUnit: "KG",
          quantity: 0.5,
          minimumQuantity: 1,
          kind: "BELOW_MINIMUM",
        },
      ],
    });
    renderPanel();

    expect(await screen.findByText("Mussarela")).toBeInTheDocument();
    expect(screen.getByText("Precisa de ajuste")).toBeInTheDocument();
    expect(screen.getByText("Abaixo do mínimo")).toBeInTheDocument();
    expect(screen.getByText("-0,2 kg")).toBeInTheDocument();
    expect(
      await screen.findByText(/1 precisam de ajuste · 1 abaixo do mínimo/),
    ).toBeInTheDocument();
  });

  it("sem alertas, diz que está tudo em dia", async () => {
    vi.spyOn(alertsApi, "summary").mockResolvedValue({
      belowMinimum: 0,
      needsAdjustment: 0,
      total: 0,
    });
    vi.spyOn(alertsApi, "list").mockResolvedValue({
      ...page,
      totalElements: 0,
      content: [],
    });
    renderPanel();

    expect(await screen.findByText(/Tudo em dia/)).toBeInTheDocument();
  });
});
