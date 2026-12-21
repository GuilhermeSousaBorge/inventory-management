// Chamada de /api/units/{id}/purchase-forecast e as regras da tela que não dependem do
// React: agrupar por fornecedor e transformar um grupo no rascunho de uma compra.

import type { PurchaseDraft } from "@/features/purchases/schemas";
import { api } from "@/lib/api/client";
import { toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";
import { centsToText, numberToText } from "@/lib/format";

export type PurchaseForecast = Schema<"PurchaseForecastResponse">;
export type ForecastLine = Schema<"ForecastLine">;

export const FORECAST_KEY = "forecast";
export const DEFAULT_DAYS = 7;
/** O mesmo limite do backend (INVALID_FORECAST_DAYS). */
export const MAX_DAYS = 60;

export const forecastApi = {
  get: (unitId: string, days: number) =>
    api<PurchaseForecast>(
      `/units/${unitId}/purchase-forecast${toQueryString({ days })}`,
    ),
};

export type SupplierGroup = {
  supplier: ForecastLine["supplier"];
  lines: ForecastLine[];
};

export function needsPurchase(line: ForecastLine): boolean {
  return line.suggestedQuantity !== null && line.suggestedQuantity > 0;
}

/** Só o que precisa comprar, por fornecedor em ordem alfabética; "sem fornecedor" por último. */
export function groupBySupplier(lines: ForecastLine[]): SupplierGroup[] {
  const groups = new Map<string, SupplierGroup>();
  for (const line of lines.filter(needsPurchase)) {
    const key = line.supplier?.id ?? "";
    const group = groups.get(key) ?? { supplier: line.supplier, lines: [] };
    group.lines.push(line);
    groups.set(key, group);
  }
  return [...groups.values()].sort((a, b) => {
    if (!a.supplier || !b.supplier) {
      return Number(!a.supplier) - Number(!b.supplier);
    }
    return a.supplier.name.localeCompare(b.supplier.name, "pt-BR");
  });
}

/**
 * Valores para abrir o formulário de compra preenchido. Sem custo médio, o valor fica
 * vazio: a pessoa precisa digitar, em vez de aceitar um zero sem perceber.
 */
export function toPurchaseDraft(
  unitId: string,
  group: SupplierGroup,
): PurchaseDraft {
  return {
    unitId,
    supplierId: group.supplier?.id ?? "",
    ingredients: group.lines.map((line) => line.ingredient),
    items: group.lines.map((line) => ({
      ingredientId: line.ingredient.id,
      amount: numberToText(line.suggestedQuantity ?? 0),
      unit: line.measureUnit,
      total:
        line.estimatedCostCents === null
          ? ""
          : centsToText(line.estimatedCostCents),
    })),
  };
}
