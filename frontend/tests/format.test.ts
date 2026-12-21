// Leitura e formatação de números no padrão brasileiro (src/lib/format.ts).

import { describe, expect, it } from "vitest";
import {
  formatMoney,
  formatQuantity,
  parseDecimal,
  parseMoneyToCents,
} from "@/lib/format";

describe("parseDecimal", () => {
  it("aceita vírgula, ponto e milhar", () => {
    expect(parseDecimal("1,5")).toBe(1.5);
    expect(parseDecimal("1.5")).toBe(1.5);
    expect(parseDecimal("1.234,5")).toBe(1234.5);
    expect(parseDecimal(" 25 ")).toBe(25);
  });

  it("devolve NaN para texto que não é número", () => {
    expect(parseDecimal("")).toBeNaN();
    expect(parseDecimal("abc")).toBeNaN();
    expect(parseDecimal("1,2,3")).toBeNaN();
  });
});

describe("parseMoneyToCents", () => {
  it("converte reais em centavos inteiros, sem erro de ponto flutuante", () => {
    expect(parseMoneyToCents("12,90")).toBe(1290);
    expect(parseMoneyToCents("0,1")).toBe(10);
    expect(parseMoneyToCents("1.112,50")).toBe(111250);
  });
});

describe("formatação", () => {
  it("mostra quantidade e dinheiro em pt-BR", () => {
    expect(formatQuantity(1.5, "kg")).toBe("1,5 kg");
    expect(formatMoney(1290).replace(/\s/g, " ")).toBe("R$ 12,90");
  });
});
