// Tela de previsão: separa o que comprar do que falta histórico, agrupa por fornecedor e
// abre a compra preenchida. A API é substituída por spies.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  type ForecastLine,
  forecastApi,
  groupBySupplier,
  toPurchaseDraft,
} from "@/features/forecast/api";
import { ForecastPage } from "@/features/forecast/components/forecast-page";
import { ingredientsApi, measureUnitsApi } from "@/features/ingredients/api";
import { type Purchase, purchasesApi } from "@/features/purchases/api";
import { suppliersApi } from "@/features/suppliers/api";
import { unitsApi } from "@/features/units/api";

const emptyPage = {
  content: [],
  page: 0,
  size: 100,
  totalElements: 0,
  totalPages: 0,
};

function line(name: string, overrides: Partial<ForecastLine> = {}) {
  return {
    ingredient: { id: name, name },
    supplier: { id: "s1", name: "Moinho" },
    measureUnit: "KG",
    historyDays: 28,
    dailyAverage: 1,
    balance: 5,
    needsAdjustment: false,
    minimumQuantity: 3,
    pendingQuantity: 0,
    suggestedQuantity: 12.5,
    estimatedCostCents: 6250,
    ...overrides,
  } satisfies ForecastLine;
}

function renderPage() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <ForecastPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.restoreAllMocks();
  sessionStorage.clear();
  vi.spyOn(unitsApi, "list").mockResolvedValue({
    ...emptyPage,
    content: [{ id: "unit-1", name: "Centro", address: null, active: true }],
  });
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
  vi.spyOn(suppliersApi, "list").mockResolvedValue({
    ...emptyPage,
    content: [
      {
        id: "s1",
        name: "Moinho",
        cnpj: null,
        contactName: null,
        phone: null,
        email: null,
        active: true,
      },
    ],
  });
  vi.spyOn(ingredientsApi, "list").mockResolvedValue(emptyPage);
  vi.spyOn(forecastApi, "get").mockResolvedValue({
    unit: { id: "unit-1", name: "Centro" },
    days: 7,
    historyFrom: "2026-11-23",
    historyTo: "2026-12-20",
    lines: [
      line("Farinha"),
      line("Orégano", {
        historyDays: 3,
        dailyAverage: null,
        suggestedQuantity: null,
        estimatedCostCents: null,
      }),
      line("Sal", { suggestedQuantity: 0, estimatedCostCents: 0 }),
    ],
  });
});

describe("ForecastPage", () => {
  it("separa o que comprar, o que não tem histórico e o que já está coberto", async () => {
    renderPage();

    const buy = await screen.findByRole("region", { name: "Moinho" });
    expect(within(buy).getByText("Farinha")).toBeInTheDocument();
    expect(await within(buy).findByText("12,5 kg")).toBeInTheDocument();
    expect(within(buy).queryByText("Sal")).not.toBeInTheDocument();
    const insufficient = screen.getByRole("region", {
      name: "Histórico insuficiente",
    });
    expect(within(insufficient).getByText("Orégano")).toBeInTheDocument();
    expect(screen.getByText("Já cobertos (1)")).toBeInTheDocument();
  });

  it("abre a compra preenchida e só grava quando a pessoa salva", async () => {
    const create = vi
      .spyOn(purchasesApi, "create")
      .mockResolvedValue({} as Purchase);
    renderPage();

    await userEvent.click(
      await screen.findByRole("button", { name: "Criar compra" }),
    );
    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByLabelText("Quantidade")).toHaveValue("12,5");
    expect(within(dialog).getByLabelText("Valor total (R$)")).toHaveValue(
      "62,50",
    );
    expect(create).not.toHaveBeenCalled();

    await waitFor(() =>
      expect(within(dialog).getByLabelText("Fornecedor")).toHaveValue("s1"),
    );
    await userEvent.click(
      within(dialog).getByRole("button", { name: "Salvar" }),
    );
    await waitFor(() =>
      expect(create).toHaveBeenCalledWith({
        unitId: "unit-1",
        supplierId: "s1",
        notes: undefined,
        items: [
          {
            ingredientId: "Farinha",
            quantity: { amount: 12.5, unit: "KG" },
            totalCents: 6250,
          },
        ],
      }),
    );
  });

  it("não consulta com dias inválidos", async () => {
    renderPage();
    await screen.findByText("Farinha");
    const field = screen.getByLabelText("Dias a cobrir");
    await userEvent.clear(field);

    expect(screen.getByRole("alert")).toHaveTextContent("Informe de 1 a 60");
    expect(forecastApi.get).toHaveBeenCalledTimes(1);

    await userEvent.type(field, "14");
    await waitFor(() =>
      expect(forecastApi.get).toHaveBeenLastCalledWith("unit-1", 14),
    );
  });
});

describe("groupBySupplier e toPurchaseDraft", () => {
  it("deixa os sem fornecedor por último e ignora o que não precisa comprar", () => {
    const groups = groupBySupplier([
      line("Sal", { supplier: null }),
      line("Queijo", { supplier: { id: "s2", name: "Laticínios" } }),
      line("Farinha"),
      line("Açúcar", { suggestedQuantity: 0 }),
    ]);
    expect(groups.map((group) => group.supplier?.name)).toEqual([
      "Laticínios",
      "Moinho",
      undefined,
    ]);
  });

  it("sem custo médio, o valor fica vazio em vez de zero", () => {
    const [group] = groupBySupplier([
      line("Sal", { supplier: null, estimatedCostCents: null }),
    ]);
    const draft = toPurchaseDraft("unit-1", group);
    expect(draft.supplierId).toBe("");
    expect(draft.items[0].total).toBe("");
  });
});
