"use client";

// Tela de compras (admin e gerente). Lista com filtro por unidade e situação.
//
// Compra pendente pode ser editada, recebida (dá entrada no estoque) ou cancelada.
// Receber e cancelar pedem confirmação porque não voltam atrás.

import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { Ban, PackageCheck, Pencil, Plus } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { ConfirmDialog } from "@/components/resource/confirm-dialog";
import { PageHeader } from "@/components/resource/page-header";
import { Pagination } from "@/components/resource/pagination";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { NativeSelect } from "@/components/ui/native-select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { MOVEMENTS_KEY, STOCK_KEY } from "@/features/stock/api";
import { UnitSelect } from "@/features/units/components/unit-select";
import { useUnitOptions } from "@/features/units/hooks";
import { formatDateTime, formatMoney } from "@/lib/format";
import {
  PURCHASES_KEY,
  type Purchase,
  type PurchaseStatus,
  purchasesApi,
  statusLabels,
} from "../api";
import { PurchaseFormDialog } from "./purchase-form-dialog";

const STATUS_VARIANT: Record<
  PurchaseStatus,
  "default" | "secondary" | "outline"
> = {
  PENDING: "default",
  RECEIVED: "secondary",
  CANCELED: "outline",
};

type Confirmation = { purchase: Purchase; action: "receive" | "cancel" };

export function PurchasesPage() {
  const queryClient = useQueryClient();
  const units = useUnitOptions();
  const [unitId, setUnitId] = useState("");
  const [status, setStatus] = useState<PurchaseStatus | "">("PENDING");
  const [page, setPage] = useState(0);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<Purchase | undefined>();
  const [confirmation, setConfirmation] = useState<Confirmation | null>(null);

  const params = { unitId, status, page };
  const purchases = useQuery({
    queryKey: [PURCHASES_KEY, params],
    queryFn: () => purchasesApi.list(params),
    placeholderData: keepPreviousData,
  });

  const close = useMutation({
    mutationFn: ({ purchase, action }: Confirmation) =>
      action === "receive"
        ? purchasesApi.receive(purchase.id)
        : purchasesApi.cancel(purchase.id),
    onSuccess: (_, { action }) => {
      toast.success(
        action === "receive"
          ? "Compra recebida: estoque atualizado"
          : "Compra cancelada",
      );
      setConfirmation(null);
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: [PURCHASES_KEY] }),
        queryClient.invalidateQueries({ queryKey: [STOCK_KEY] }),
        queryClient.invalidateQueries({ queryKey: [MOVEMENTS_KEY] }),
      ]);
    },
    onError: (error) => toast.error(error.message),
  });

  function openForm(purchase?: Purchase) {
    setEditing(purchase);
    setFormOpen(true);
  }

  const unitList = units.data?.content ?? [];
  const rows = purchases.data?.content;
  return (
    <section className="space-y-4">
      <PageHeader
        title="Compras"
        description="Pedidos aos fornecedores. O estoque recebe os itens quando a compra é marcada como recebida."
      />
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <UnitSelect
          units={unitList}
          value={unitId}
          emptyLabel="Todas as unidades"
          onChange={(id) => {
            setUnitId(id);
            setPage(0);
          }}
        />
        <NativeSelect
          aria-label="Filtrar por situação"
          className="w-44"
          value={status}
          onChange={(event) => {
            setStatus(event.target.value as PurchaseStatus | "");
            setPage(0);
          }}
        >
          <option value="">Todas as situações</option>
          {Object.entries(statusLabels).map(([code, label]) => (
            <option key={code} value={code}>
              {label}
            </option>
          ))}
        </NativeSelect>
        <Button className="sm:ml-auto" onClick={() => openForm()}>
          <Plus /> Nova compra
        </Button>
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Criada em</TableHead>
            <TableHead>Unidade</TableHead>
            <TableHead>Fornecedor</TableHead>
            <TableHead>Itens</TableHead>
            <TableHead className="text-right">Total</TableHead>
            <TableHead>Situação</TableHead>
            <TableHead className="text-right">
              <span className="sr-only">Ações</span>
            </TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {purchases.isLoading && (
            <TableRow>
              <TableCell colSpan={7} className="text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {rows?.length === 0 && (
            <TableRow>
              <TableCell colSpan={7} className="text-muted-foreground">
                Nenhuma compra encontrada.
              </TableCell>
            </TableRow>
          )}
          {rows?.map((purchase) => (
            <TableRow key={purchase.id}>
              <TableCell className="whitespace-nowrap">
                {formatDateTime(purchase.createdAt)}
              </TableCell>
              <TableCell>{purchase.unit.name}</TableCell>
              <TableCell>{purchase.supplier.name}</TableCell>
              <TableCell className="max-w-64 truncate">
                {purchase.items.map((item) => item.ingredient.name).join(", ")}
              </TableCell>
              <TableCell className="text-right tabular-nums">
                {formatMoney(purchase.totalCents)}
              </TableCell>
              <TableCell>
                <Badge variant={STATUS_VARIANT[purchase.status]}>
                  {statusLabels[purchase.status]}
                </Badge>
              </TableCell>
              <TableCell className="text-right whitespace-nowrap">
                {purchase.status === "PENDING" && (
                  <>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      aria-label={`Editar compra de ${purchase.supplier.name}`}
                      onClick={() => openForm(purchase)}
                    >
                      <Pencil />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      aria-label={`Receber compra de ${purchase.supplier.name}`}
                      onClick={() =>
                        setConfirmation({ purchase, action: "receive" })
                      }
                    >
                      <PackageCheck />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      aria-label={`Cancelar compra de ${purchase.supplier.name}`}
                      onClick={() =>
                        setConfirmation({ purchase, action: "cancel" })
                      }
                    >
                      <Ban />
                    </Button>
                  </>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
      {purchases.data && (
        <Pagination
          page={purchases.data.page}
          totalPages={purchases.data.totalPages}
          totalElements={purchases.data.totalElements}
          onPage={setPage}
        />
      )}
      <PurchaseFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        purchase={editing}
        units={unitList}
        defaultUnitId={unitId || unitList[0]?.id || ""}
      />
      <ConfirmDialog
        open={confirmation !== null}
        onOpenChange={(open) => !open && setConfirmation(null)}
        title={
          confirmation?.action === "receive"
            ? "Receber compra?"
            : "Cancelar compra?"
        }
        description={
          confirmation?.action === "receive"
            ? "Todos os itens entram no estoque da unidade agora. Não dá para desfazer; um erro depois se corrige com ajuste."
            : "A compra deixa de valer e não poderá mais ser recebida."
        }
        confirmLabel={
          confirmation?.action === "receive" ? "Receber" : "Cancelar compra"
        }
        destructive={confirmation?.action === "cancel"}
        isPending={close.isPending}
        onConfirm={() => confirmation && close.mutate(confirmation)}
      />
    </section>
  );
}
