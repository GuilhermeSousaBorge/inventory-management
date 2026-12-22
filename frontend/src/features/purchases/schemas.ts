// Validação do formulário de compra. Quantidade e preço são texto ("2,5" e "112,50")
// e viram número (e centavos) só no envio.

import { z } from "zod";
import { positiveAmount } from "@/features/stock/schemas";
import { parseMoneyToCents } from "@/lib/format";

export const purchaseItemSchema = z.object({
  ingredientId: z.string().min(1, "Escolha o ingrediente"),
  amount: positiveAmount,
  unit: z.enum(["KG", "G", "L", "ML", "UN"]),
  total: z
    .string()
    .refine((text) => parseMoneyToCents(text) >= 0, "Informe o valor (R$)"),
});

export const purchaseSchema = z
  .object({
    unitId: z.string().min(1, "Escolha a unidade"),
    supplierId: z.string().min(1, "Escolha o fornecedor"),
    notes: z.string().trim().max(500, "Até 500 caracteres"),
    items: z.array(purchaseItemSchema).min(1, "Adicione pelo menos um item"),
  })
  // mesma regra do backend (DUPLICATE_INGREDIENT), mostrada antes de enviar
  .superRefine((values, context) => {
    const seen = new Set<string>();
    values.items.forEach((item, index) => {
      if (item.ingredientId && seen.has(item.ingredientId)) {
        context.addIssue({
          code: "custom",
          path: ["items", index, "ingredientId"],
          message: "Ingrediente repetido",
        });
      }
      seen.add(item.ingredientId);
    });
  });

export type PurchaseFormValues = z.infer<typeof purchaseSchema>;

/** Valores para abrir uma compra nova já preenchida (vem da previsão de compras). */
export type PurchaseDraft = Pick<
  PurchaseFormValues,
  "unitId" | "supplierId" | "items"
> & {
  /** Nomes dos ingredientes, para aparecerem mesmo se não couberem na lista de opções. */
  ingredients: { id: string; name: string }[];
};
