// Chamadas de /api/units. Os tipos vêm do OpenAPI; as funções, da fábrica resourceApi.

import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Unit = Schema<"UnitResponse">;
export type UnitInput = Schema<"UnitRequest">;
type UnitPage = Schema<"PageResponseUnitResponse">;

export const UNITS_KEY = "units";
export const unitsApi = resourceApi<Unit, UnitInput, UnitPage>("/units");
