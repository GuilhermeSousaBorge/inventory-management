// Chamadas de /api/reports. Cada relatório recebe a unidade (vazia = todas as da
// pessoa) e o período em dias, e volta inteiro, sem paginação: tem no máximo uma linha
// por ingrediente ou variação do cardápio.

import { api } from "@/lib/api/client";
import { toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";
import type { Period } from "@/lib/period";

export type ConsumptionReport = Schema<"ConsumptionReport">;
export type LossReport = Schema<"LossReport">;
export type SalesReport = Schema<"SalesReport">;

export type ReportFilters = Period & { unitId: string };

export const REPORTS_KEY = "reports";

export const reportsApi = {
  consumption: (filters: ReportFilters) =>
    api<ConsumptionReport>(`/reports/consumption${toQueryString(filters)}`),
  losses: (filters: ReportFilters) =>
    api<LossReport>(`/reports/losses${toQueryString(filters)}`),
  sales: (filters: ReportFilters) =>
    api<SalesReport>(`/reports/sales${toQueryString(filters)}`),
};
