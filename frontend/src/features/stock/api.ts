// Chamadas do estoque de uma unidade (/api/units/{unitId}/stock e /movements).
// Os tipos vêm do OpenAPI; a unidade entra em todo caminho porque o estoque é por loja.

import { api } from "@/lib/api/client";
import { type QueryParams, toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type StockItem = Schema<"StockItemResponse">;
export type Movement = Schema<"MovementResponse">;
export type MovementType = Movement["type"];
export type MinimumInput = Schema<"MinimumRequest">;
export type LossInput = Schema<"LossRequest">;
export type AdjustmentInput = Schema<"AdjustmentRequest">;
export type TransferInput = Schema<"TransferRequest">;
type StockPage = Schema<"PageResponseStockItemResponse">;
type MovementPage = Schema<"PageResponseMovementResponse">;

export const STOCK_KEY = "stock";
export const MOVEMENTS_KEY = "movements";

const post = <T>(path: string, body: unknown) =>
  api<T>(path, { method: "POST", body: JSON.stringify(body) });

export const stockApi = {
  list: (unitId: string, params: QueryParams) =>
    api<StockPage>(`/units/${unitId}/stock${toQueryString(params)}`),
  defineMinimum: (unitId: string, ingredientId: string, input: MinimumInput) =>
    api<StockItem>(`/units/${unitId}/stock/${ingredientId}/minimum`, {
      method: "PUT",
      body: JSON.stringify(input),
    }),
};

export const movementsApi = {
  list: (unitId: string, params: QueryParams) =>
    api<MovementPage>(`/units/${unitId}/movements${toQueryString(params)}`),
  loss: (unitId: string, input: LossInput) =>
    post<Movement>(`/units/${unitId}/movements/losses`, input),
  adjust: (unitId: string, input: AdjustmentInput) =>
    post<Movement>(`/units/${unitId}/movements/adjustments`, input),
  transfer: (unitId: string, input: TransferInput) =>
    post<Movement>(`/units/${unitId}/movements/transfers`, input),
};

/** Rótulo de cada tipo na tela (docs/dominio.md, "Tipos de movimentação"). */
export const movementLabels: Record<MovementType, string> = {
  PURCHASE: "Entrada por compra",
  ORDER_CONSUMPTION: "Consumo em pedido",
  ORDER_REVERSAL: "Estorno de pedido",
  WASTE: "Desperdício",
  SPOILAGE: "Descarte por validade",
  ADJUSTMENT: "Ajuste de inventário",
  TRANSFER_OUT: "Transferência enviada",
  TRANSFER_IN: "Transferência recebida",
};
