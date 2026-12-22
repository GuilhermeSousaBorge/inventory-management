// Opção do resumo por e-mail em "Minha conta": quem vê e o que é enviado.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { NotificationSettings } from "@/features/account/components/notification-settings";
import { authApi, type User } from "@/features/auth/api";
import { notificationsApi } from "@/features/users/api";

const user = (role: User["role"], enabled: boolean): User => ({
  id: "u1",
  name: "Ana",
  email: "ana@pizzaria.com",
  role,
  active: true,
  units: [],
  stockSummaryEnabled: enabled,
});

function renderAs(role: User["role"]) {
  vi.spyOn(authApi, "me").mockResolvedValue(user(role, true));
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <NotificationSettings />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.restoreAllMocks();
});

describe("NotificationSettings", () => {
  it("gerente desliga o resumo e a tela mostra o que foi gravado", async () => {
    const change = vi
      .spyOn(notificationsApi, "changeOwn")
      .mockResolvedValue(user("MANAGER", false));
    renderAs("MANAGER");

    const box = await screen.findByRole("checkbox", { name: /resumo/ });
    expect(box).toBeChecked();
    await userEvent.click(box);

    await waitFor(() => expect(box).not.toBeChecked());
    expect(change.mock.calls[0][0]).toEqual({ stockSummaryEnabled: false });
  });

  it("atendente não vê a opção", async () => {
    renderAs("ATTENDANT");
    await waitFor(() => expect(authApi.me).toHaveBeenCalled());
    expect(screen.queryByRole("checkbox")).not.toBeInTheDocument();
  });
});
