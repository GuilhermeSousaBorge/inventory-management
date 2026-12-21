// Regras do formulário de compra que a tela confere antes de enviar.

import { describe, expect, it } from "vitest";
import { purchaseSchema } from "@/features/purchases/schemas";

const item = (ingredientId: string) => ({
  ingredientId,
  amount: "25",
  unit: "KG" as const,
  total: "112,50",
});

describe("purchaseSchema", () => {
  it("aceita uma compra válida", () => {
    const result = purchaseSchema.safeParse({
      unitId: "u1",
      supplierId: "s1",
      notes: "",
      items: [item("i1"), item("i2")],
    });
    expect(result.success).toBe(true);
  });

  it("recusa ingrediente repetido, apontando a segunda linha", () => {
    const result = purchaseSchema.safeParse({
      unitId: "u1",
      supplierId: "s1",
      notes: "",
      items: [item("i1"), item("i1")],
    });
    expect(result.success).toBe(false);
    expect(result.error?.issues[0].path).toEqual(["items", 1, "ingredientId"]);
  });

  it("recusa quantidade zero e compra sem itens", () => {
    expect(
      purchaseSchema.safeParse({
        unitId: "u1",
        supplierId: "s1",
        notes: "",
        items: [{ ...item("i1"), amount: "0" }],
      }).success,
    ).toBe(false);
    expect(
      purchaseSchema.safeParse({
        unitId: "u1",
        supplierId: "s1",
        notes: "",
        items: [],
      }).success,
    ).toBe(false);
  });
});
