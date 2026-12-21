// Validação do formulário de unidade. Os limites repetem os do backend (Unit.java)
// para o erro aparecer antes de enviar; o backend valida de novo de qualquer jeito.

import { z } from "zod";

export const unitSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Informe o nome")
    .max(120, "Até 120 caracteres"),
  address: z.string().trim().max(255, "Até 255 caracteres"),
});

export type UnitFormValues = z.infer<typeof unitSchema>;
