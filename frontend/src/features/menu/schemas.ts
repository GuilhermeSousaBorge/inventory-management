// Validação do formulário de produto: nome, descrição e uma lista de variações, cada uma
// com preço e a sua própria lista de ingredientes (a ficha técnica).
//
// Quantidade e preço são texto no formulário ("0,25" e "54,90") e viram número só no
// envio, como nos formulários de estoque e de compra.

import { z } from "zod";
import { positiveAmount } from "@/features/stock/schemas";
import { parseMoneyToCents } from "@/lib/format";

export const recipeLineSchema = z.object({
  ingredientId: z.string().min(1, "Escolha o ingrediente"),
  amount: positiveAmount,
  unit: z.enum(["KG", "G", "L", "ML", "UN"]),
});

export const variantSchema = z
  .object({
    name: z.string().trim().min(1, "Informe o nome (P, M, G ou Única)").max(40),
    price: z
      .string()
      .refine((text) => parseMoneyToCents(text) >= 0, "Informe o preço (R$)"),
    recipe: z
      .array(recipeLineSchema)
      .min(1, "A ficha técnica precisa de pelo menos um ingrediente"),
  })
  // mesma regra do backend (DUPLICATE_INGREDIENT), mostrada antes de enviar
  .superRefine((variant, context) => {
    const seen = new Set<string>();
    variant.recipe.forEach((line, index) => {
      if (line.ingredientId && seen.has(line.ingredientId)) {
        context.addIssue({
          code: "custom",
          path: ["recipe", index, "ingredientId"],
          message: "Ingrediente repetido",
        });
      }
      seen.add(line.ingredientId);
    });
  });

export const productSchema = z
  .object({
    name: z.string().trim().min(1, "Informe o nome").max(120),
    description: z.string().trim().max(255, "Até 255 caracteres"),
    variants: z.array(variantSchema).min(1, "Adicione pelo menos uma variação"),
  })
  // nomes de variação não se repetem (DUPLICATE_VARIANT), sem diferenciar maiúsculas
  .superRefine((product, context) => {
    const seen = new Set<string>();
    product.variants.forEach((variant, index) => {
      const key = variant.name.trim().toLowerCase();
      if (key && seen.has(key)) {
        context.addIssue({
          code: "custom",
          path: ["variants", index, "name"],
          message: "Variação repetida",
        });
      }
      seen.add(key);
    });
  });

export type ProductFormValues = z.infer<typeof productSchema>;
export type RecipeLineValues = z.infer<typeof recipeLineSchema>;
