// Chamadas de /api/ingredients e da tabela de conversão (/api/measure-units).

import { api } from "@/lib/api/client";
import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Ingredient = Schema<"IngredientResponse">;
export type IngredientInput = Schema<"IngredientRequest">;
export type MeasureUnit = Schema<"MeasureUnitResponse">;
export type MeasureUnitCode = MeasureUnit["code"];
type IngredientPage = Schema<"PageResponseIngredientResponse">;

export const INGREDIENTS_KEY = "ingredients";
export const ingredientsApi = resourceApi<
  Ingredient,
  IngredientInput,
  IngredientPage
>("/ingredients");

export const measureUnitsApi = {
  list: () => api<MeasureUnit[]>("/measure-units"),
};
