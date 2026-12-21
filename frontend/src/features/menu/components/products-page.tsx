"use client";

// Tela do cardápio. Todos os perfis consultam (o atendente precisa ver o que vende);
// admin e gerente criam, editam, desativam e reativam produtos.
//
// O preço é o mesmo em todas as unidades (catálogo único), por isso esta tela não tem
// seletor de unidade.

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
import { formatMoney } from "@/lib/format";
import { PRODUCTS_KEY, type Product, productsApi } from "../api";
import { ProductFormDialog } from "./product-form-dialog";

export function ProductsPage() {
  const { data: me } = useMe();
  const list = useListState();
  const products = useResourceList(PRODUCTS_KEY, productsApi, list.params);
  const toggle = useToggleActive(PRODUCTS_KEY, productsApi);
  const [editing, setEditing] = useState<Product | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const canEdit = me ? can.editCatalog(me.role) : false;

  function openForm(product?: Product) {
    setEditing(product);
    setFormOpen(true);
  }

  return (
    <section className="space-y-4">
      <PageHeader
        title="Cardápio"
        description="Produtos, variações e fichas técnicas. Preço e ficha valem para todas as unidades."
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
              <Plus /> Novo produto
            </Button>
          )
        }
      />
      <ResourceTable
        rows={products.data?.content}
        isLoading={products.isLoading}
        emptyMessage="Nenhum produto encontrado."
        columns={[
          { header: "Nome", cell: (product) => product.name },
          {
            header: "Variações e preços",
            cell: (product) =>
              product.variants
                .map(
                  (variant) =>
                    `${variant.name} ${formatMoney(variant.priceCents)}`,
                )
                .join(" · "),
          },
          {
            header: "Descrição",
            cell: (product) => product.description ?? "—",
            className: "text-muted-foreground",
          },
        ]}
        actions={
          canEdit
            ? (product) => (
                <RowActions
                  name={product.name}
                  active={product.active}
                  onEdit={() => openForm(product)}
                  onToggleActive={() =>
                    toggle.mutate({ id: product.id, active: product.active })
                  }
                  disabled={toggle.isPending}
                />
              )
            : undefined
        }
      />
      {products.data && (
        <Pagination
          page={products.data.page}
          totalPages={products.data.totalPages}
          totalElements={products.data.totalElements}
          onPage={list.setPage}
        />
      )}
      <ProductFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        product={editing}
      />
    </section>
  );
}
