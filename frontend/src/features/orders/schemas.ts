// Validação dos formulários de pedido e de cancelamento.

import { z } from "zod";

export const orderItemSchema = z.object({
  variantId: z.string().min(1, "Escolha o item"),
  quantity: z
    .string()
    .refine(
      (text) => /^\d+$/.test(text.trim()) && Number(text) >= 1,
      "Informe uma quantidade inteira",
    )
    .refine((text) => Number(text) <= 99, "Até 99"),
});

export const orderSchema = z
  .object({
    unitId: z.string().min(1, "Escolha a unidade"),
    notes: z.string().trim().max(500, "Até 500 caracteres"),
    items: z.array(orderItemSchema).min(1, "Adicione pelo menos um item"),
  })
  // mesma regra do backend (DUPLICATE_VARIANT): o mesmo item vira uma linha com quantidade maior
  .superRefine((values, context) => {
    const seen = new Set<string>();
    values.items.forEach((item, index) => {
      if (item.variantId && seen.has(item.variantId)) {
        context.addIssue({
          code: "custom",
          path: ["items", index, "variantId"],
          message: "Item repetido: aumente a quantidade da outra linha",
        });
      }
      seen.add(item.variantId);
    });
  });

/**
 * Cancelamento. O motivo é obrigatório só se o pedido já estava em preparo (o backend
 * confere também); por isso a regra depende de um campo que não vai para a API.
 */
export const cancelSchema = z
  .object({
    inPreparation: z.boolean(),
    reason: z.string().trim().max(255, "Até 255 caracteres"),
    stock: z.enum(["RETURN", "DISCARD"]),
  })
  .refine((values) => !values.inPreparation || values.reason.length > 0, {
    path: ["reason"],
    message: "Informe o motivo: o cancelamento mexe no estoque",
  });

export type OrderFormValues = z.infer<typeof orderSchema>;
export type CancelFormValues = z.infer<typeof cancelSchema>;
