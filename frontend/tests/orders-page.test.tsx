// Tela de pedidos: as ações que cada situação oferece. A API é substituída por spies.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { authApi } from "@/features/auth/api";
import { type Order, ordersApi } from "@/features/orders/api";
import { OrdersPage } from "@/features/orders/components/orders-page";
import { unitsApi } from "@/features/units/api";

function order(id: string, status: Order["status"]): Order {
  return {
    id,
    unit: { id: "unit-1", name: "Centro" },
    status,
    notes: null,
    items: [
      {
        variantId: "v1",
        productName: "Margherita",
        variantName: "G",
        quantity: 2,
        unitPriceCents: 5000,
        subtotalCents: 10000,
      },
    ],
    totalCents: 10000,
    createdBy: { id: "u1", name: "Ana" },
    createdAt: "2026-12-21T12:00:00Z",
    startedBy: null,
    startedAt: null,
    closedBy: null,
    closedAt: null,
    cancelReason: null,
    canceledStock: null,
  };
}

beforeEach(() => {
  vi.restoreAllMocks();
  vi.spyOn(authApi, "me").mockResolvedValue({
    id: "u1",
    name: "Ana",
    email: "ana@pizzaria.com",
    role: "ATTENDANT",
    active: true,
    units: [],
    stockSummaryEnabled: true,
  });
  vi.spyOn(unitsApi, "list").mockResolvedValue({
    content: [{ id: "unit-1", name: "Centro", address: null, active: true }],
    page: 0,
    size: 100,
    totalElements: 1,
    totalPages: 1,
  });
  vi.spyOn(ordersApi, "list").mockResolvedValue({
    content: [
      order("aaaaaaaa-1111", "PENDING"),
      order("bbbbbbbb-2222", "IN_PREPARATION"),
      order("cccccccc-3333", "COMPLETED"),
    ],
    page: 0,
    size: 20,
    totalElements: 3,
    totalPages: 1,
  });
});

function renderPage() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <OrdersPage />
    </QueryClientProvider>,
  );
}

describe("OrdersPage", () => {
  it("mostra os itens e o total", async () => {
    renderPage();
    expect(await screen.findAllByText("2x Margherita G")).toHaveLength(3);
    expect(screen.getAllByText("R$ 100,00")).toHaveLength(3);
  });

  it("recebido pode ser editado, preparado e cancelado", async () => {
    renderPage();
    expect(
      await screen.findByRole("button", { name: "Preparar pedido aaaaaaaa" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Editar pedido aaaaaaaa" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Cancelar pedido aaaaaaaa" }),
    ).toBeInTheDocument();
  });

  it("em preparo pode ser concluído ou cancelado, mas não editado", async () => {
    renderPage();
    expect(
      await screen.findByRole("button", { name: "Concluir pedido bbbbbbbb" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Cancelar pedido bbbbbbbb" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Editar pedido bbbbbbbb" }),
    ).not.toBeInTheDocument();
  });

  it("concluído não tem ações", async () => {
    renderPage();
    await screen.findAllByText("2x Margherita G");
    expect(
      screen.queryByRole("button", { name: /pedido cccccccc/ }),
    ).not.toBeInTheDocument();
  });
});
