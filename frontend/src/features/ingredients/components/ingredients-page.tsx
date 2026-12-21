"use client";

// Tela de ingredientes, com filtro por categoria. Admin e gerente editam;
// atendente só consulta. Saldo e estoque mínimo por unidade ficam na tela de Estoque.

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
import { NativeSelect } from "@/components/ui/native-select";
import { useMe } from "@/features/auth/hooks";
import { can } from "@/features/auth/permissions";
import { INGREDIENTS_KEY, type Ingredient, ingredientsApi } from "../api";
import { useCategoryOptions, useMeasureUnits } from "../hooks";
import { IngredientFormDialog } from "./ingredient-form-dialog";

export function IngredientsPage() {
  const { data: me } = useMe();
  const list = useListState();
  const [categoryId, setCategoryId] = useState("");
  const ingredients = useResourceList(INGREDIENTS_KEY, ingredientsApi, {
    ...list.params,
    categoryId,
  });
  const categories = useCategoryOptions();
  const measureUnits = useMeasureUnits();
  const toggle = useToggleActive(INGREDIENTS_KEY, ingredientsApi);
  const [editing, setEditing] = useState<Ingredient | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const canEdit = me ? can.editCatalog(me.role) : false;

  function openForm(ingredient?: Ingredient) {
    setEditing(ingredient);
    setFormOpen(true);
  }

  function symbolOf(code: Ingredient["measureUnit"]) {
    return (
      measureUnits.data?.find((unit) => unit.code === code)?.symbol ?? code
    );
  }

  return (
    <section className="space-y-4">
      <PageHeader
        title="Ingredientes"
        description="Insumos controlados no estoque. O catálogo vale para todas as unidades."
      />
      <ListToolbar
        search={list.search}
        onSearch={list.setSearch}
        searchPlaceholder="Buscar por nome"
        showInactive={list.showInactive}
        onShowInactive={list.setShowInactive}
        action={
          <div className="flex gap-2">
            <NativeSelect
              aria-label="Filtrar por categoria"
              className="w-48"
              value={categoryId}
              onChange={(event) => {
                setCategoryId(event.target.value);
                list.setPage(0);
              }}
            >
              <option value="">Todas as categorias</option>
              {categories.data?.content.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name}
                </option>
              ))}
            </NativeSelect>
            {canEdit && (
              <Button onClick={() => openForm()}>
                <Plus /> Novo ingrediente
              </Button>
            )}
          </div>
        }
      />
      <ResourceTable
        rows={ingredients.data?.content}
        isLoading={ingredients.isLoading}
        emptyMessage="Nenhum ingrediente encontrado."
        columns={[
          { header: "Nome", cell: (ingredient) => ingredient.name },
          {
            header: "Categoria",
            cell: (ingredient) => ingredient.category.name,
          },
          {
            header: "Medida",
            cell: (ingredient) => symbolOf(ingredient.measureUnit),
          },
          {
            header: "Fornecedor padrão",
            cell: (ingredient) => ingredient.defaultSupplier?.name ?? "—",
            className: "text-muted-foreground",
          },
        ]}
        actions={
          canEdit
            ? (ingredient) => (
                <RowActions
                  name={ingredient.name}
                  active={ingredient.active}
                  onEdit={() => openForm(ingredient)}
                  onToggleActive={() =>
                    toggle.mutate({
                      id: ingredient.id,
                      active: ingredient.active,
                    })
                  }
                  disabled={toggle.isPending}
                />
              )
            : undefined
        }
      />
      {ingredients.data && (
        <Pagination
          page={ingredients.data.page}
          totalPages={ingredients.data.totalPages}
          totalElements={ingredients.data.totalElements}
          onPage={list.setPage}
        />
      )}
      <IngredientFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        ingredient={editing}
      />
    </section>
  );
}
