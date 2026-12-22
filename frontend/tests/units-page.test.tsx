// Tela de unidades: o que cada perfil vê. A API é substituída por spies.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { authApi, type User } from "@/features/auth/api";
import { unitsApi } from "@/features/units/api";
import { UnitsPage } from "@/features/units/components/units-page";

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
      <UnitsPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.restoreAllMocks();
  vi.spyOn(unitsApi, "list").mockResolvedValue({
    content: [{ id: "1", name: "Centro", address: null, active: true }],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  });
});

describe("UnitsPage", () => {
  it("admin vê os botões de gestão", async () => {
    renderAs("ADMIN");

    expect(await screen.findByText("Centro")).toBeInTheDocument();
    expect(
      await screen.findByRole("button", { name: /Nova unidade/ }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Editar Centro" }),
    ).toBeInTheDocument();
  });

  it("atendente só consulta", async () => {
    renderAs("ATTENDANT");

    expect(await screen.findByText("Centro")).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /Nova unidade/ }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Editar Centro" }),
    ).not.toBeInTheDocument();
  });

  it("pede só as ativas por padrão", async () => {
    renderAs("ADMIN");

    await screen.findByText("Centro");
    expect(unitsApi.list).toHaveBeenCalledWith(
      expect.objectContaining({ active: true, page: 0 }),
    );
  });
});
