"use client";

// Gestão de usuários (só admin; a rota da API responde 403 para os outros perfis).

import { KeyRound, Plus } from "lucide-react";
import { useState } from "react";
import {
  useListState,
  useResourceList,
  useToggleActive,
} from "@/components/resource/hooks";
import { ListToolbar } from "@/components/resource/list-toolbar";
import { PageHeader } from "@/components/resource/page-header";
import { Pagination } from "@/components/resource/pagination";
import { ResourceTable } from "@/components/resource/resource-table";
import { RowActions } from "@/components/resource/row-actions";
import { Button } from "@/components/ui/button";
import { roleLabels } from "@/features/auth/api";
import { useMe } from "@/features/auth/hooks";
import { type ManagedUser, USERS_KEY, usersApi } from "../api";
import { ResetPasswordDialog } from "./reset-password-dialog";
import { UserFormDialog } from "./user-form-dialog";

export function UsersPage() {
  const { data: me } = useMe();
  const list = useListState();
  const users = useResourceList(USERS_KEY, usersApi, list.params);
  const toggle = useToggleActive(USERS_KEY, usersApi);
  const [editing, setEditing] = useState<ManagedUser | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const [resetting, setResetting] = useState<ManagedUser | undefined>();

  function openForm(user?: ManagedUser) {
    setEditing(user);
    setFormOpen(true);
  }

  return (
    <section className="space-y-4">
      <PageHeader
        title="Usuários"
        description="Quem pode entrar no sistema. Desativar alguém encerra o acesso na hora."
      />
      <ListToolbar
        search={list.search}
        onSearch={list.setSearch}
        searchPlaceholder="Buscar por nome ou e-mail"
        showInactive={list.showInactive}
        onShowInactive={list.setShowInactive}
        action={
          <Button onClick={() => openForm()}>
            <Plus /> Novo usuário
          </Button>
        }
      />
      <ResourceTable
        rows={users.data?.content}
        isLoading={users.isLoading}
        emptyMessage="Nenhum usuário encontrado."
        columns={[
          { header: "Nome", cell: (user) => user.name },
          {
            header: "E-mail",
            cell: (user) => user.email,
            className: "text-muted-foreground",
          },
          { header: "Perfil", cell: (user) => roleLabels[user.role] },
          {
            header: "Unidades",
            cell: (user) =>
              user.role === "ADMIN"
                ? "Todas"
                : user.units.map((unit) => unit.name).join(", "),
          },
        ]}
        actions={(user) => (
          <div className="flex justify-end gap-1">
            <Button
              variant="ghost"
              size="icon-sm"
              aria-label={`Redefinir senha de ${user.name}`}
              onClick={() => setResetting(user)}
            >
              <KeyRound />
            </Button>
            <RowActions
              name={user.name}
              active={user.active}
              onEdit={() => openForm(user)}
              onToggleActive={() =>
                toggle.mutate({ id: user.id, active: user.active })
              }
              disabled={toggle.isPending || user.id === me?.id}
            />
          </div>
        )}
      />
      {users.data && (
        <Pagination
          page={users.data.page}
          totalPages={users.data.totalPages}
          totalElements={users.data.totalElements}
          onPage={list.setPage}
        />
      )}
      <UserFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        user={editing}
        isSelf={editing !== undefined && editing.id === me?.id}
      />
      <ResetPasswordDialog
        user={resetting}
        onOpenChange={(open) => {
          if (!open) {
            setResetting(undefined);
          }
        }}
      />
    </section>
  );
}
