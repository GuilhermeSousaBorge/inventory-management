// Chamadas de /api/orders. Os tipos vêm do OpenAPI.
//
// Não usa a fábrica resourceApi: pedido não tem desativar/reativar, e sim preparar,
// concluir e cancelar, e o corpo de criar (com unidade) é diferente do de editar.

import { api } from "@/lib/api/client";
import { type QueryParams, toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Order = Schema<"OrderResponse">;
export type OrderStatus = Order["status"];
export type CreateOrderInput = Schema<"CreateOrderRequest">;
export type UpdateOrderInput = Schema<"UpdateOrderRequest">;
export type CancelOrderInput = Schema<"CancelOrderRequest">;
export type CanceledStock = NonNullable<CancelOrderInput["stock"]>;
type OrderPage = Schema<"PageResponseOrderResponse">;

export const ORDERS_KEY = "orders";

const send = <T>(path: string, method: string, body?: unknown) =>
  api<T>(path, {
    method,
    body: body === undefined ? undefined : JSON.stringify(body),
  });

export const ordersApi = {
  list: (params: QueryParams) =>
    api<OrderPage>(`/orders${toQueryString(params)}`),
  create: (input: CreateOrderInput) => send<Order>("/orders", "POST", input),
  update: (id: string, input: UpdateOrderInput) =>
    send<Order>(`/orders/${id}`, "PUT", input),
  /** Manda para a cozinha: o estoque baixa pela ficha técnica neste momento. */
  start: (id: string) => send<Order>(`/orders/${id}/start`, "POST"),
  complete: (id: string) => send<Order>(`/orders/${id}/complete`, "POST"),
  cancel: (id: string, input: CancelOrderInput) =>
    send<Order>(`/orders/${id}/cancel`, "POST", input),
};

export const statusLabels: Record<OrderStatus, string> = {
  PENDING: "Recebido",
  IN_PREPARATION: "Em preparo",
  COMPLETED: "Concluído",
  CANCELED: "Cancelado",
};

export const canceledStockLabels: Record<CanceledStock, string> = {
  RETURN: "Ingredientes voltaram ao estoque",
  DISCARD: "Ingredientes descartados",
};
