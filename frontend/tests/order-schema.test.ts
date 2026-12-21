// Regras dos formulários de pedido, de cancelamento e de produto que a tela confere
// antes de enviar (o backend confere de novo).

import { describe, expect, it } from "vitest";
import { productSchema } from "@/features/menu/schemas";
import { cancelSchema, orderSchema } from "@/features/orders/schemas";

describe("orderSchema", () => {
  it("aceita quantidade inteira e recusa fração ou zero", () => {
    const order = (quantity: string) =>
      orderSchema.safeParse({
        unitId: "u1",
        notes: "",
        items: [{ variantId: "v1", quantity }],
      }).success;
    expect(order("2")).toBe(true);
    expect(order("1,5")).toBe(false);
    expect(order("0")).toBe(false);
  });

  it("recusa o mesmo item em duas linhas", () => {
    const result = orderSchema.safeParse({
      unitId: "u1",
      notes: "",
      items: [
        { variantId: "v1", quantity: "1" },
        { variantId: "v1", quantity: "2" },
      ],
    });
    expect(result.success).toBe(false);
    expect(result.error?.issues[0].path).toEqual(["items", 1, "variantId"]);
  });
});

describe("cancelSchema", () => {
  it("motivo é opcional antes do preparo e obrigatório durante", () => {
    const cancel = (inPreparation: boolean, reason: string) =>
      cancelSchema.safeParse({ inPreparation, reason, stock: "RETURN" })
        .success;
    expect(cancel(false, "")).toBe(true);
    expect(cancel(true, "  ")).toBe(false);
    expect(cancel(true, "cliente desistiu")).toBe(true);
  });
});

describe("productSchema", () => {
  const line = { ingredientId: "i1", amount: "250", unit: "G" as const };

  it("recusa variação sem ficha técnica e variação repetida", () => {
    const empty = productSchema.safeParse({
      name: "Margherita",
      description: "",
      variants: [{ name: "G", price: "69,90", recipe: [] }],
    });
    expect(empty.success).toBe(false);

    const repeated = productSchema.safeParse({
      name: "Margherita",
      description: "",
      variants: [
        { name: "G", price: "69,90", recipe: [line] },
        { name: "g", price: "59,90", recipe: [line] },
      ],
    });
    expect(repeated.success).toBe(false);
    expect(repeated.error?.issues[0].path).toEqual(["variants", 1, "name"]);
  });
});
