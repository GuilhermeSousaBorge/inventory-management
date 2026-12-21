// Validação do formulário de fornecedor. O CNPJ só tem a checagem de formato aqui
// (14 letras ou números, sem contar a pontuação); os dígitos verificadores são
// conferidos no backend (Cnpj.java), que devolve INVALID_CNPJ.

import { z } from "zod";

const cnpjCharacters = (value: string) => value.replace(/[.\-/\s]/g, "");

export const supplierSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Informe o nome")
    .max(150, "Até 150 caracteres"),
  cnpj: z
    .string()
    .trim()
    .refine(
      (value) =>
        value === "" || /^[A-Za-z0-9]{12}\d{2}$/.test(cnpjCharacters(value)),
      "CNPJ deve ter 14 caracteres",
    ),
  contactName: z.string().trim().max(120, "Até 120 caracteres"),
  phone: z.string().trim().max(20, "Até 20 caracteres"),
  email: z.union([z.literal(""), z.email("E-mail inválido")]),
});

export type SupplierFormValues = z.infer<typeof supplierSchema>;
