"use client";

// Tela de categorias de ingredientes. Admin e gerente editam; atendente só consulta.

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
import { CATEGORIES_KEY, type Category, categoriesApi } from "../api";
import { CategoryFormDialog } from "./category-form-dialog";

export function CategoriesPage() {
  const { data: me } = useMe();
  const list = useListState();
  const categories = useResourceList(
    CATEGORIES_KEY,
    categoriesApi,
    list.params,
  );
  const toggle = useToggleActive(CATEGORIES_KEY, categoriesApi);
  const [editing, setEditing] = useState<Category | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const canEdit = me ? can.editCatalog(me.role) : false;

  function openForm(category?: Category) {
    setEditing(category);
    setFormOpen(true);
  }

  return (
    <section className="space-y-4">
      <PageHeader
        title="Categorias"
        description="Agrupam os ingredientes (laticínios, embalagens). Valem para todas as unidades."
      />
      <ListToolbar
        search={list.search}
        onSearch={list.setSearch}
        searchPlaceholder="Buscar por nome"
        showInactive={list.showInactive}
        onShowInactive={list.setShowInactive}
        action={
          canEdit && (
            <Button onClick={() => openForm()}>
              <Plus /> Nova categoria
            </Button>
          )
        }
      />
      <ResourceTable
        rows={categories.data?.content}
        isLoading={categories.isLoading}
        emptyMessage="Nenhuma categoria encontrada."
        columns={[
          { header: "Nome", cell: (category) => category.name },
          {
            header: "Descrição",
            cell: (category) => category.description ?? "—",
            className: "text-muted-foreground",
          },
        ]}
        actions={
          canEdit
            ? (category) => (
                <RowActions
                  name={category.name}
                  active={category.active}
                  onEdit={() => openForm(category)}
                  onToggleActive={() =>
                    toggle.mutate({ id: category.id, active: category.active })
                  }
                  disabled={toggle.isPending}
                />
              )
            : undefined
        }
      />
      {categories.data && (
        <Pagination
          page={categories.data.page}
          totalPages={categories.data.totalPages}
          totalElements={categories.data.totalElements}
          onPage={list.setPage}
        />
      )}
      <CategoryFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        category={editing}
      />
    </section>
  );
}
