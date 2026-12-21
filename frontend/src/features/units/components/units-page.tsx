"use client";

// Tela de unidades. Todos veem (o backend já filtra: gerente e atendente só recebem
// as unidades deles); só o admin vê os botões de criar, editar e desativar.

import { Plus } from "lucide-react";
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
import { useMe } from "@/features/auth/hooks";
import { can } from "@/features/auth/permissions";
import { UNITS_KEY, type Unit, unitsApi } from "../api";
import { UnitFormDialog } from "./unit-form-dialog";

export function UnitsPage() {
  const { data: me } = useMe();
  const list = useListState();
  const units = useResourceList(UNITS_KEY, unitsApi, list.params);
  const toggle = useToggleActive(UNITS_KEY, unitsApi);
  const [editing, setEditing] = useState<Unit | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const canManage = me ? can.manageUnits(me.role) : false;

  function openForm(unit?: Unit) {
    setEditing(unit);
    setFormOpen(true);
  }

  return (
    <section className="space-y-4">
      <PageHeader
        title="Unidades"
        description={
          canManage
            ? "Lojas da pizzaria. Estoque, compras e pedidos são sempre de uma unidade."
            : "As unidades em que você trabalha."
        }
      />
      <ListToolbar
        search={list.search}
        onSearch={list.setSearch}
        searchPlaceholder="Buscar por nome"
        showInactive={list.showInactive}
        onShowInactive={list.setShowInactive}
        action={
          canManage && (
            <Button onClick={() => openForm()}>
              <Plus /> Nova unidade
            </Button>
          )
        }
      />
      <ResourceTable
        rows={units.data?.content}
        isLoading={units.isLoading}
        emptyMessage="Nenhuma unidade encontrada."
        columns={[
          { header: "Nome", cell: (unit) => unit.name },
          {
            header: "Endereço",
            cell: (unit) => unit.address ?? "—",
            className: "text-muted-foreground",
          },
        ]}
        actions={
          canManage
            ? (unit) => (
                <RowActions
                  name={unit.name}
                  active={unit.active}
                  onEdit={() => openForm(unit)}
                  onToggleActive={() =>
                    toggle.mutate({ id: unit.id, active: unit.active })
                  }
                  disabled={toggle.isPending}
                />
              )
            : undefined
        }
      />
      {units.data && (
        <Pagination
          page={units.data.page}
          totalPages={units.data.totalPages}
          totalElements={units.data.totalElements}
          onPage={list.setPage}
        />
      )}
      <UnitFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        unit={editing}
      />
    </section>
  );
}
