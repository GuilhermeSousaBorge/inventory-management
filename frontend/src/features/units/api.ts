// Chamadas de /api/units. Os tipos vêm do OpenAPI; as funções, da fábrica resourceApi.

import { api } from "@/lib/api/client";
import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Unit = Schema<"UnitResponse">;
export type UnitInput = Schema<"UnitRequest">;
type UnitPage = Schema<"PageResponseUnitResponse">;

export const UNITS_KEY = "units";
export const unitsApi = resourceApi<Unit, UnitInput, UnitPage>("/units");

export type UnitSummary = Schema<"UnitSummary">;
type UnitSummaryPage = Schema<"PageResponseUnitSummary">;

/** Destinos de transferência: todas as unidades ativas, inclusive fora do vínculo. */
export const transferDestinationsApi = {
  list: () => api<UnitSummaryPage>("/units/transfer-destinations?size=100"),
};
