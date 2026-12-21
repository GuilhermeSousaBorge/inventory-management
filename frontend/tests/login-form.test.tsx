// Formulário de login usado como o usuário usa: digita, clica e vê o resultado.
// A API é substituída por um spy; o roteador do Next por um mock.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { authApi } from "@/features/auth/api";
import { LoginForm } from "@/features/auth/components/login-form";
import { ApiError } from "@/lib/api/errors";

const replace = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ replace }) }));

function renderForm() {
  const client = new QueryClient({
    defaultOptions: { mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <LoginForm />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.restoreAllMocks();
  replace.mockReset();
});

describe("LoginForm", () => {
  it("valida os campos antes de chamar a API", async () => {
    const login = vi.spyOn(authApi, "login");
    renderForm();

    await userEvent.click(screen.getByRole("button", { name: "Entrar" }));

    expect(
      await screen.findByText("Informe um e-mail válido"),
    ).toBeInTheDocument();
    expect(screen.getByText("Informe a senha")).toBeInTheDocument();
    expect(login).not.toHaveBeenCalled();
  });

  it("entra e vai para o início", async () => {
    const login = vi.spyOn(authApi, "login").mockResolvedValue({
      id: "1",
      name: "Ana",
      email: "ana@pizzaria.com",
      role: "ADMIN",
      active: true,
      units: [],
      stockSummaryEnabled: true,
    });
    renderForm();

    await userEvent.type(screen.getByLabelText("E-mail"), "ana@pizzaria.com");
    await userEvent.type(screen.getByLabelText("Senha"), "segredo");
    await userEvent.click(screen.getByRole("button", { name: "Entrar" }));

    expect(login).toHaveBeenCalledWith(
      { email: "ana@pizzaria.com", password: "segredo" },
      expect.anything(),
    );
    await vi.waitFor(() => expect(replace).toHaveBeenCalledWith("/inicio"));
  });

  it("mostra a mensagem do backend quando as credenciais estão erradas", async () => {
    vi.spyOn(authApi, "login").mockRejectedValue(
      new ApiError(401, "INVALID_CREDENTIALS", "E-mail ou senha inválidos"),
    );
    renderForm();

    await userEvent.type(screen.getByLabelText("E-mail"), "ana@pizzaria.com");
    await userEvent.type(screen.getByLabelText("Senha"), "errada");
    await userEvent.click(screen.getByRole("button", { name: "Entrar" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "E-mail ou senha inválidos",
    );
  });
});
