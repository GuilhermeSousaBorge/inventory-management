// Regras do formulário de usuário que dependem de mais de um campo.

import { describe, expect, it } from "vitest";
import {
  changePasswordSchema,
  createUserSchema,
} from "@/features/users/schemas";

const base = {
  name: "Bia",
  email: "bia@pizzaria.com",
  password: "senha-inicial-1",
};

describe("createUserSchema", () => {
  it("gerente sem unidade é recusado", () => {
    const result = createUserSchema.safeParse({
      ...base,
      role: "MANAGER",
      unitIds: [],
    });

    expect(result.success).toBe(false);
    expect(result.error?.issues[0].path).toEqual(["unitIds"]);
  });

  it("admin não precisa de unidade", () => {
    expect(
      createUserSchema.safeParse({ ...base, role: "ADMIN", unitIds: [] })
        .success,
    ).toBe(true);
  });

  it("senha acima de 72 caracteres é recusada (limite do BCrypt)", () => {
    const result = createUserSchema.safeParse({
      ...base,
      role: "ADMIN",
      unitIds: [],
      password: "a".repeat(73),
    });

    expect(result.success).toBe(false);
  });
});

describe("changePasswordSchema", () => {
  it("confirmação diferente aponta o campo de confirmação", () => {
    const result = changePasswordSchema.safeParse({
      currentPassword: "atual",
      newPassword: "senha-nova-1",
      confirmation: "outra-coisa",
    });

    expect(result.error?.issues[0].path).toEqual(["confirmation"]);
  });
});
