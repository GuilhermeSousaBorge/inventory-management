// Chamadas de autenticação. Os tipos vêm do OpenAPI (Schema<...>), nunca escritos à mão.

import { api } from "@/lib/api/client";
import type { Schema } from "@/lib/api/types";
import type { LoginInput } from "./schemas";

export type User = Schema<"UserResponse">;
export type Role = User["role"];

export const authApi = {
  login: (input: LoginInput) =>
    api<User>("/auth/login", { method: "POST", body: JSON.stringify(input) }),
  logout: () => api<void>("/auth/logout", { method: "POST" }),
  me: () => api<User>("/me"),
};

export const roleLabels: Record<Role, string> = {
  ADMIN: "Administrador",
  MANAGER: "Gerente",
  ATTENDANT: "Atendente",
};
