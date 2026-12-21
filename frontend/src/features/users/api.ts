// Chamadas de /api/users (só admin) e de /api/me/password e
// /api/me/notifications (qualquer perfil).
// Criar e editar usam corpos diferentes: a senha só vai na criação.

import { api } from "@/lib/api/client";
import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type ManagedUser = Schema<"UserResponse">;
export type CreateUserInput = Schema<"CreateUserRequest">;
export type UpdateUserInput = Schema<"UpdateUserRequest">;
type UserPage = Schema<"PageResponseUserResponse">;

export const USERS_KEY = "users";

/** O "TRequest" aceita os dois corpos; o hook decide qual mandar. */
export const usersApi = resourceApi<
  ManagedUser,
  CreateUserInput | UpdateUserInput,
  UserPage
>("/users");

export const passwordApi = {
  /** Admin define uma senha nova para alguém; as sessões dessa pessoa caem. */
  reset: (id: string, input: Schema<"ResetPasswordRequest">) =>
    api<void>(`/users/${id}/password`, {
      method: "PUT",
      body: JSON.stringify(input),
    }),
  /** O próprio usuário troca a senha informando a atual. */
  changeOwn: (input: Schema<"ChangePasswordRequest">) =>
    api<void>("/me/password", { method: "PUT", body: JSON.stringify(input) }),
};

export const notificationsApi = {
  /** A própria pessoa liga ou desliga os avisos; volta o usuário atualizado. */
  changeOwn: (input: Schema<"NotificationSettingsRequest">) =>
    api<ManagedUser>("/me/notifications", {
      method: "PUT",
      body: JSON.stringify(input),
    }),
};
