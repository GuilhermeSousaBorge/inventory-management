// Chamadas de /api/suppliers. Os tipos vêm do OpenAPI; as funções, da fábrica resourceApi.

import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Supplier = Schema<"SupplierResponse">;
export type SupplierInput = Schema<"SupplierRequest">;
type SupplierPage = Schema<"PageResponseSupplierResponse">;

export const SUPPLIERS_KEY = "suppliers";
export const suppliersApi = resourceApi<Supplier, SupplierInput, SupplierPage>(
  "/suppliers",
);
