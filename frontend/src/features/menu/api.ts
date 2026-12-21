// Chamadas de /api/products (cardápio). Os tipos vêm do OpenAPI.
//
// O produto segue o contrato de todo cadastro (listar, criar, editar, desativar,
// reativar), então usa a fábrica resourceApi. A diferença é o corpo: o produto vai
// inteiro, com variações e fichas técnicas.

import { resourceApi } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type Product = Schema<"ProductResponse">;
export type ProductVariant = Schema<"VariantResponse">;
export type ProductInput = Schema<"ProductRequest">;
type ProductPage = Schema<"PageResponseProductResponse">;

export const PRODUCTS_KEY = "products";
export const productsApi = resourceApi<Product, ProductInput, ProductPage>(
  "/products",
);

/** "Margherita G", ou só "Coca-Cola" quando a variação é a única e se chama "Única". */
export function variantLabel(productName: string, variantName: string) {
  return variantName.toLowerCase() === "única"
    ? productName
    : `${productName} ${variantName}`;
}
