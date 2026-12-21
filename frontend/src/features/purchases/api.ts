// Chamadas de /api/purchases. Os tipos vêm do OpenAPI.
//
// Não usa a fábrica resourceApi: compra não tem desativar/reativar, e sim receber e
// cancelar, e o corpo de criar (com unidade) é diferente do de editar (sem unidade).

import { api } from "@/lib/api/client";
import { type QueryParams, toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Purchase = Schema<"PurchaseResponse">;
export type PurchaseStatus = Purchase["status"];
export type CreatePurchaseInput = Schema<"CreatePurchaseRequest">;
export type UpdatePurchaseInput = Schema<"UpdatePurchaseRequest">;
type PurchasePage = Schema<"PageResponsePurchaseResponse">;

export const PURCHASES_KEY = "purchases";

const send = <T>(path: string, method: string, body?: unknown) =>
  api<T>(path, {
    method,
    body: body === undefined ? undefined : JSON.stringify(body),
  });

export const purchasesApi = {
  list: (params: QueryParams) =>
    api<PurchasePage>(`/purchases${toQueryString(params)}`),
  create: (input: CreatePurchaseInput) =>
    send<Purchase>("/purchases", "POST", input),
  update: (id: string, input: UpdatePurchaseInput) =>
    send<Purchase>(`/purchases/${id}`, "PUT", input),
  receive: (id: string) => send<Purchase>(`/purchases/${id}/receive`, "POST"),
  cancel: (id: string) => send<Purchase>(`/purchases/${id}/cancel`, "POST"),
};

export const statusLabels: Record<PurchaseStatus, string> = {
  PENDING: "Pendente",
  RECEIVED: "Recebida",
  CANCELED: "Cancelada",
};
