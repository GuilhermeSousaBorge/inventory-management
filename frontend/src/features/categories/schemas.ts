// Validação do formulário de categoria (limites iguais aos de Category.java).

import { z } from "zod";

export const categorySchema = z.object({
  name: z.string().trim().min(1, "Informe o nome").max(80, "Até 80 caracteres"),
  description: z.string().trim().max(255, "Até 255 caracteres"),
});

export type CategoryFormValues = z.infer<typeof categorySchema>;
