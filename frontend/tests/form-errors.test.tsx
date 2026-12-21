// showApiError: erro do backend vai para o campo certo do formulário.

import { renderHook } from "@testing-library/react";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import { showApiError } from "@/components/resource/form-errors";
import { ApiError } from "@/lib/api/errors";

vi.mock("sonner", () => ({ toast: { error: vi.fn() } }));

function setup() {
  return renderHook(() => useForm<{ name: string; cnpj: string }>()).result
    .current;
}

describe("showApiError", () => {
  it("usa o code para escolher o campo", () => {
    const form = setup();

    showApiError(
      form,
      new ApiError(
        409,
        "UNIT_NAME_TAKEN",
        "Já existe uma unidade com este nome",
      ),
      { UNIT_NAME_TAKEN: "name" },
    );

    expect(form.getFieldState("name").error?.message).toBe(
      "Já existe uma unidade com este nome",
    );
  });

  it("espalha os erros de validação por campo", () => {
    const form = setup();

    showApiError(
      form,
      new ApiError(400, "VALIDATION_ERROR", "Dados inválidos", [
        { field: "cnpj", message: "inválido" },
      ]),
    );

    expect(form.getFieldState("cnpj").error?.message).toBe("inválido");
  });
});
