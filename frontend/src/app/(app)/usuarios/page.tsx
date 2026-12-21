// Rota /usuarios (só admin vê o link; a API recusa os demais perfis).

import { UsersPage } from "@/features/users/components/users-page";

export default function Page() {
  return <UsersPage />;
}
