"use client";

// Tela de fornecedores. Admin e gerente editam; atendente só consulta.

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
import { SUPPLIERS_KEY, type Supplier, suppliersApi } from "../api";
import { SupplierFormDialog } from "./supplier-form-dialog";

export function SuppliersPage() {
  const { data: me } = useMe();
  const list = useListState();
  const suppliers = useResourceList(SUPPLIERS_KEY, suppliersApi, list.params);
  const toggle = useToggleActive(SUPPLIERS_KEY, suppliersApi);
  const [editing, setEditing] = useState<Supplier | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const canEdit = me ? can.editCatalog(me.role) : false;

  function openForm(supplier?: Supplier) {
    setEditing(supplier);
    setFormOpen(true);
  }

  return (
    <section className="space-y-4">
      <PageHeader
        title="Fornecedores"
        description="Quem vende ingredientes para a pizzaria. Valem para todas as unidades."
      />
      <ListToolbar
        search={list.search}
        onSearch={list.setSearch}
        searchPlaceholder="Buscar por nome ou contato"
        showInactive={list.showInactive}
        onShowInactive={list.setShowInactive}
        action={
          canEdit && (
            <Button onClick={() => openForm()}>
              <Plus /> Novo fornecedor
            </Button>
          )
        }
      />
      <ResourceTable
        rows={suppliers.data?.content}
        isLoading={suppliers.isLoading}
        emptyMessage="Nenhum fornecedor encontrado."
        columns={[
          { header: "Nome", cell: (supplier) => supplier.name },
          {
            header: "CNPJ",
            cell: (supplier) => supplier.cnpj ?? "—",
            className: "font-mono text-xs",
          },
          {
            header: "Contato",
            cell: (supplier) =>
              [supplier.contactName, supplier.phone, supplier.email]
                .filter(Boolean)
                .join(" · ") || "—",
            className: "text-muted-foreground",
          },
        ]}
        actions={
          canEdit
            ? (supplier) => (
                <RowActions
                  name={supplier.name}
                  active={supplier.active}
                  onEdit={() => openForm(supplier)}
                  onToggleActive={() =>
                    toggle.mutate({ id: supplier.id, active: supplier.active })
                  }
                  disabled={toggle.isPending}
                />
              )
            : undefined
        }
      />
      {suppliers.data && (
        <Pagination
          page={suppliers.data.page}
          totalPages={suppliers.data.totalPages}
          totalElements={suppliers.data.totalElements}
          onPage={list.setPage}
        />
      )}
      <SupplierFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        supplier={editing}
      />
    </section>
  );
}
