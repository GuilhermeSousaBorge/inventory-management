// Validação dos formulários de estoque. A quantidade é texto no formulário
// ("1,5") e vira número só no envio (parseDecimal), para aceitar vírgula.

import { z } from "zod";
import { parseDecimal } from "@/lib/format";

const measureUnit = z.enum(["KG", "G", "L", "ML", "UN"], "Escolha a medida");

/** Quantidade maior que zero, com até 3 casas (o mesmo limite do backend). */
export const positiveAmount = z
  .string()
  .refine(
    (text) => parseDecimal(text) > 0,
    "Informe uma quantidade maior que zero",
  )
  .refine(hasAtMostThreeDecimals, "Até 3 casas decimais");

/** Zero ou mais: usado na contagem do ajuste ("acabou" é zero). */
export const nonNegativeAmount = z
  .string()
  .refine((text) => parseDecimal(text) >= 0, "Informe a quantidade contada")
  .refine(hasAtMostThreeDecimals, "Até 3 casas decimais");

function hasAtMostThreeDecimals(text: string) {
  const value = parseDecimal(text);
  return Number.isNaN(value) || Math.round(value * 1000) === value * 1000;
}

const reason = z.string().trim().max(255, "Até 255 caracteres");

export const lossSchema = z.object({
  type: z.enum(["WASTE", "SPOILAGE"]),
  amount: positiveAmount,
  unit: measureUnit,
  reason,
});

export const adjustmentSchema = z.object({
  amount: nonNegativeAmount,
  unit: measureUnit,
  reason: reason.min(1, "Informe o motivo do ajuste"),
});

export const transferSchema = z.object({
  destinationUnitId: z.string().min(1, "Escolha a unidade de destino"),
  amount: positiveAmount,
  unit: measureUnit,
  reason,
});

/** Mínimo vazio quer dizer "sem mínimo". */
export const minimumSchema = z.object({
  amount: z
    .string()
    .refine(
      (text) => text.trim() === "" || parseDecimal(text) >= 0,
      "Informe um número ou deixe vazio",
    ),
  unit: measureUnit,
});

export type LossFormValues = z.infer<typeof lossSchema>;
export type AdjustmentFormValues = z.infer<typeof adjustmentSchema>;
export type TransferFormValues = z.infer<typeof transferSchema>;
export type MinimumFormValues = z.infer<typeof minimumSchema>;
