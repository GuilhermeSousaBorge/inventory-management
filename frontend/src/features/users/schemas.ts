// Validação dos formulários de usuário e de senha.
//
// Senha de 8 a 72 caracteres, igual ao backend: o BCrypt ignora o que passa de 72 bytes.
// A regra "gerente e atendente precisam de unidade" fica no superRefine, porque
// depende de dois campos ao mesmo tempo (perfil e unidades).

import { z } from "zod";

const password = z
  .string()
  .min(8, "Mínimo de 8 caracteres")
  .max(72, "Máximo de 72 caracteres");

const userFields = {
  name: z
    .string()
    .trim()
    .min(1, "Informe o nome")
    .max(120, "Até 120 caracteres"),
  email: z.email("E-mail inválido"),
  role: z.enum(["ADMIN", "MANAGER", "ATTENDANT"]),
  unitIds: z.array(z.string()),
};

function requireUnits(
  values: { role: string; unitIds: string[] },
  ctx: z.RefinementCtx,
) {
  if (values.role !== "ADMIN" && values.unitIds.length === 0) {
    ctx.addIssue({
      code: "custom",
      path: ["unitIds"],
      message: "Escolha pelo menos uma unidade",
    });
  }
}

export const createUserSchema = z
  .object({ ...userFields, password })
  .superRefine(requireUnits);

export const updateUserSchema = z.object(userFields).superRefine(requireUnits);

export type UserFormValues = z.infer<typeof createUserSchema>;

export const resetPasswordSchema = z.object({ password });

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, "Informe a senha atual"),
    newPassword: password,
    confirmation: z.string(),
  })
  .refine((values) => values.newPassword === values.confirmation, {
    path: ["confirmation"],
    message: "As senhas não conferem",
  });

export type ChangePasswordValues = z.infer<typeof changePasswordSchema>;
