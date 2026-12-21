// Leva os erros do backend para dentro do formulário.
//
// Dois tipos de erro chegam do backend:
// - 400 VALIDATION_ERROR com "errors" por campo (anotações @NotBlank, @Size...)
// - erros de regra com um "code" (UNIT_NAME_TAKEN, INVALID_CNPJ...)
// Os dois viram mensagem embaixo do campo certo. O que não tem campo vira toast.

import type { FieldValues, Path, UseFormReturn } from "react-hook-form";
import { toast } from "sonner";
import { ApiError } from "@/lib/api/errors";

export function showApiError<T extends FieldValues>(
  form: UseFormReturn<T>,
  error: unknown,
  fieldByCode: Partial<Record<string, Path<T>>> = {},
) {
  if (!(error instanceof ApiError)) {
    toast.error("Erro inesperado. Tente novamente.");
    return;
  }
  const field = fieldByCode[error.code];
  if (field) {
    form.setError(field, { message: error.message });
    return;
  }
  if (error.fieldErrors.length > 0) {
    for (const fieldError of error.fieldErrors) {
      form.setError(fieldError.field as Path<T>, {
        message: fieldError.message,
      });
    }
    return;
  }
  toast.error(error.message);
}
