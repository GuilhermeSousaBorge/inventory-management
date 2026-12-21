"use client";

// Tela de pedidos. Os três perfis usam (no balcão, quem registra e acompanha costuma ser
// o atendente); cada um só vê os pedidos das unidades em que trabalha.
//
// Ações por situação, na ordem do ciclo:
//   Recebido   → Editar, Preparar (dá a baixa no estoque), Cancelar
//   Em preparo → Concluir, Cancelar (pede motivo e o destino dos ingredientes)
//   Concluído e Cancelado → nenhuma
// "Preparar" pede confirmação porque mexe no estoque.

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Ban, Check, ChefHat, Pencil, Plus } from "lucide-react";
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
import { variantLabel } from "@/features/menu/api";
import { UnitSelect } from "@/features/units/components/unit-select";
import { useUnitOptions } from "@/features/units/hooks";
import { formatDateTime, formatMoney, shortId } from "@/lib/format";
import {
  ORDERS_KEY,
  type Order,
  type OrderStatus,
  ordersApi,
  statusLabels,
} from "../api";
import { useOrderMutation } from "../hooks";
import { CancelOrderDialog } from "./cancel-order-dialog";
import { OrderFormDialog } from "./order-form-dialog";

const STATUS_VARIANT: Record<
  OrderStatus,
  "default" | "secondary" | "outline" | "destructive"
> = {
  PENDING: "default",
  IN_PREPARATION: "secondary",
  COMPLETED: "outline",
  CANCELED: "outline",
};

/** "2x Margherita G, 1x Coca-Cola" */
function itemsText(order: Order) {
  return order.items
    .map(
      (item) =>
        `${item.quantity}x ${variantLabel(item.productName, item.variantName)}`,
    )
    .join(", ");
}

type Transition = { order: Order; action: "start" | "complete" };

export function OrdersPage() {
  const units = useUnitOptions();
  const [unitId, setUnitId] = useState("");
  const [status, setStatus] = useState<OrderStatus | "">("");
  const [page, setPage] = useState(0);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<Order | undefined>();
  const [transition, setTransition] = useState<Transition | null>(null);
  const [canceling, setCanceling] = useState<Order | null>(null);

  const params = { unitId, status, page };
  const orders = useQuery({
    queryKey: [ORDERS_KEY, params],
    queryFn: () => ordersApi.list(params),
    placeholderData: keepPreviousData,
  });

  const advance = useOrderMutation(({ order, action }: Transition) =>
    action === "start"
      ? ordersApi.start(order.id)
      : ordersApi.complete(order.id),
  );

  function confirmTransition() {
    if (!transition) {
      return;
    }
    advance.mutate(transition, {
      onSuccess: (_, { action }) => {
        toast.success(
          action === "start"
            ? "Pedido em preparo: estoque atualizado"
            : "Pedido concluído",
        );
        setTransition(null);
      },
      onError: (error) => toast.error(error.message),
    });
  }

  function openForm(order?: Order) {
    setEditing(order);
    setFormOpen(true);
  }

  const unitList = units.data?.content ?? [];
  const rows = orders.data?.content;
  return (
    <section className="space-y-4">
      <PageHeader
        title="Pedidos"
        description="O estoque baixa pela ficha técnica quando o pedido vai para o preparo. Se for cancelado depois disso, os ingredientes voltam ou viram desperdício."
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
            setStatus(event.target.value as OrderStatus | "");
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
          <Plus /> Novo pedido
        </Button>
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Pedido</TableHead>
            <TableHead>Criado em</TableHead>
            <TableHead>Unidade</TableHead>
            <TableHead>Itens</TableHead>
            <TableHead className="text-right">Total</TableHead>
            <TableHead>Situação</TableHead>
            <TableHead className="text-right">
              <span className="sr-only">Ações</span>
            </TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {orders.isLoading && (
            <TableRow>
              <TableCell colSpan={7} className="text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {rows?.length === 0 && (
            <TableRow>
              <TableCell colSpan={7} className="text-muted-foreground">
                Nenhum pedido encontrado.
              </TableCell>
            </TableRow>
          )}
          {rows?.map((order) => {
            const code = shortId(order.id);
            return (
              <TableRow key={order.id}>
                <TableCell className="font-mono text-xs">{code}</TableCell>
                <TableCell className="whitespace-nowrap">
                  {formatDateTime(order.createdAt)}
                </TableCell>
                <TableCell>{order.unit.name}</TableCell>
                <TableCell className="max-w-64">
                  <span className="block truncate">{itemsText(order)}</span>
                  {order.notes && (
                    <span className="block truncate text-xs text-muted-foreground">
                      {order.notes}
                    </span>
                  )}
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatMoney(order.totalCents)}
                </TableCell>
                <TableCell>
                  <Badge
                    variant={STATUS_VARIANT[order.status]}
                    title={order.cancelReason ?? undefined}
                  >
                    {statusLabels[order.status]}
                  </Badge>
                </TableCell>
                <TableCell className="text-right whitespace-nowrap">
                  {order.status === "PENDING" && (
                    <>
                      <Button
                        variant="ghost"
                        size="icon-sm"
                        aria-label={`Editar pedido ${code}`}
                        onClick={() => openForm(order)}
                      >
                        <Pencil />
                      </Button>
                      <Button
                        variant="ghost"
                        size="icon-sm"
                        aria-label={`Preparar pedido ${code}`}
                        onClick={() =>
                          setTransition({ order, action: "start" })
                        }
                      >
                        <ChefHat />
                      </Button>
                    </>
                  )}
                  {order.status === "IN_PREPARATION" && (
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      aria-label={`Concluir pedido ${code}`}
                      onClick={() =>
                        setTransition({ order, action: "complete" })
                      }
                    >
                      <Check />
                    </Button>
                  )}
                  {(order.status === "PENDING" ||
                    order.status === "IN_PREPARATION") && (
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      aria-label={`Cancelar pedido ${code}`}
                      onClick={() => setCanceling(order)}
                    >
                      <Ban />
                    </Button>
                  )}
                </TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
      {orders.data && (
        <Pagination
          page={orders.data.page}
          totalPages={orders.data.totalPages}
          totalElements={orders.data.totalElements}
          onPage={setPage}
        />
      )}
      <OrderFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        order={editing}
        units={unitList}
        defaultUnitId={unitId || unitList[0]?.id || ""}
      />
      <ConfirmDialog
        open={transition !== null}
        onOpenChange={(open) => !open && setTransition(null)}
        title={
          transition?.action === "start"
            ? "Mandar para o preparo?"
            : "Concluir pedido?"
        }
        description={
          transition?.action === "start"
            ? "Os ingredientes da ficha técnica saem do estoque agora. Se o pedido for cancelado depois, eles podem voltar."
            : "O pedido foi entregue. Depois de concluído, ele não pode mais ser cancelado."
        }
        confirmLabel={transition?.action === "start" ? "Preparar" : "Concluir"}
        isPending={advance.isPending}
        onConfirm={confirmTransition}
      />
      <CancelOrderDialog
        order={canceling}
        onOpenChange={(open) => !open && setCanceling(null)}
      />
    </section>
  );
}
