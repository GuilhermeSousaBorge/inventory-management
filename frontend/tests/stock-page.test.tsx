// Tela de estoque: o que cada perfil vê. A API é substituída por spies.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { authApi, type User } from "@/features/auth/api";
import { categoriesApi } from "@/features/categories/api";
import { measureUnitsApi } from "@/features/ingredients/api";
import { stockApi } from "@/features/stock/api";
import { StockPage } from "@/features/stock/components/stock-page";
import { unitsApi } from "@/features/units/api";

function renderAs(role: User["role"]) {
  vi.spyOn(authApi, "me").mockResolvedValue({
    id: "u1",
    name: "Ana",
    email: "ana@pizzaria.com",
    role,
    active: true,
    units: [],
    stockSummaryEnabled: true,
  });
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <StockPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.restoreAllMocks();
  sessionStorage.clear();
  vi.spyOn(unitsApi, "list").mockResolvedValue({
    content: [{ id: "unit-1", name: "Centro", address: null, active: true }],
    page: 0,
    size: 100,
    totalElements: 1,
    totalPages: 1,
  });
  vi.spyOn(categoriesApi, "list").mockResolvedValue({
    content: [],
    page: 0,
    size: 100,
    totalElements: 0,
    totalPages: 0,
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
  vi.spyOn(stockApi, "list").mockResolvedValue({
    content: [
      {
        ingredient: { id: "i1", name: "Mussarela" },
        category: { id: "c1", name: "Laticínios" },
        measureUnit: "KG",
        quantity: 2.5,
        minimumQuantity: 5,
        belowMinimum: true,
        ingredientActive: true,
        needsAdjustment: false,
      },
      {
        ingredient: { id: "i2", name: "Farinha" },
        category: { id: "c2", name: "Secos" },
        measureUnit: "KG",
        quantity: -1.2,
        minimumQuantity: null,
        belowMinimum: false,
        ingredientActive: true,
        needsAdjustment: true,
      },
    ],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  });
});

describe("StockPage", () => {
  it("mostra o saldo da primeira unidade e o alerta de mínimo", async () => {
    renderAs("ATTENDANT");

    expect(await screen.findByText("Mussarela")).toBeInTheDocument();
    expect(screen.getByText("2,5 kg")).toBeInTheDocument();
    expect(screen.getByText("Abaixo do mínimo")).toBeInTheDocument();
    expect(stockApi.list).toHaveBeenCalledWith("unit-1", expect.anything());
  });

  it("saldo negativo deixado pelos pedidos pede ajuste", async () => {
    renderAs("ATTENDANT");

    expect(await screen.findByText("-1,2 kg")).toBeInTheDocument();
    expect(screen.getByText("Precisa de ajuste")).toBeInTheDocument();
  });

  it("atendente não vê as ações", async () => {
    renderAs("ATTENDANT");
    await screen.findByText("Mussarela");
    expect(
      screen.queryByRole("button", { name: "Ajustar Mussarela" }),
    ).not.toBeInTheDocument();
  });

  it("gerente vê perda, ajuste, transferência e mínimo", async () => {
    renderAs("MANAGER");
    expect(
      await screen.findByRole("button", { name: "Ajustar Mussarela" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Registrar perda de Mussarela" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Transferir Mussarela" }),
    ).toBeInTheDocument();
  });
});
