// Chamadas de /api/alerts/stock: o alerta de estoque baixo, calculado na hora pelo
// backend a partir dos saldos (não há alerta guardado para marcar como lido).

import { api } from "@/lib/api/client";
import { type QueryParams, toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type StockAlert = Schema<"StockAlertResponse">;
export type StockAlertSummary = Schema<"StockAlertSummary">;
type StockAlertPage = Schema<"PageResponseStockAlertResponse">;

export const ALERTS_KEY = "alerts";

export const alertsApi = {
  list: (params: QueryParams) =>
    api<StockAlertPage>(`/alerts/stock${toQueryString(params)}`),
  summary: () => api<StockAlertSummary>("/alerts/stock/summary"),
};

/** Rótulo de cada motivo na tela. */
export const alertKindLabels: Record<StockAlert["kind"], string> = {
  BELOW_MINIMUM: "Abaixo do mínimo",
  NEEDS_ADJUSTMENT: "Precisa de ajuste",
};
