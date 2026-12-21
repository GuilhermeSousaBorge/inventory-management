// Como a tela de auditoria mostra o antes e o depois de cada campo.

import { describe, expect, it } from "vitest";
import { fieldLabel, formatAuditValue } from "@/features/audit/format";

/** O Intl separa "R$" do valor com espaço não separável; aqui comparamos com espaço comum. */
function plain(text: string) {
  return text.replaceAll("\u00a0", " ");
}

describe("formatAuditValue", () => {
  it("vazio, sim e não no lugar de null e booleanos", () => {
    expect(formatAuditValue("description", null)).toBe("vazio");
    expect(formatAuditValue("active", false)).toBe("não");
  });

  it("objeto vira o nome; variação mostra o preço", () => {
    expect(formatAuditValue("category", { id: "c1", name: "Frios" })).toBe(
      "Frios",
    );
    expect(
      plain(
        formatAuditValue("variants", [
          { id: "v1", name: "P", priceCents: 3000, recipe: [] },
          { id: "v2", name: "G", priceCents: 5000, recipe: [] },
        ]),
      ),
    ).toBe("P (R$ 30,00), G (R$ 50,00)");
  });

  it("centavos viram reais e lista vazia vira nenhum", () => {
    expect(plain(formatAuditValue("totalCents", 35000))).toBe("R$ 350,00");
    expect(formatAuditValue("units", [])).toBe("nenhum");
  });

  it("campo conhecido ganha nome em português; o resto fica como veio", () => {
    expect(fieldLabel("name")).toBe("Nome");
    expect(fieldLabel("algumCampoNovo")).toBe("algumCampoNovo");
  });
});
