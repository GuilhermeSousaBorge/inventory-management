// Validação do formulário de ingrediente (limites iguais aos de Ingredient.java).
// Os seletores trabalham com texto; "" no fornecedor quer dizer "nenhum".

import { z } from "zod";

export const ingredientSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Informe o nome")
    .max(120, "Até 120 caracteres"),
  categoryId: z.string().min(1, "Escolha a categoria"),
  measureUnit: z.enum(["KG", "G", "L", "ML", "UN"], "Escolha a medida"),
  defaultSupplierId: z.string(),
  description: z.string().trim().max(255, "Até 255 caracteres"),
});

export type IngredientFormValues = z.infer<typeof ingredientSchema>;
