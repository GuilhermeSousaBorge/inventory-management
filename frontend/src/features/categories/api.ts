// Chamadas de /api/categories. Os tipos vêm do OpenAPI; as funções, da fábrica resourceApi.

import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Category = Schema<"CategoryResponse">;
export type CategoryInput = Schema<"CategoryRequest">;
type CategoryPage = Schema<"PageResponseCategoryResponse">;

export const CATEGORIES_KEY = "categories";
export const categoriesApi = resourceApi<Category, CategoryInput, CategoryPage>(
  "/categories",
);
