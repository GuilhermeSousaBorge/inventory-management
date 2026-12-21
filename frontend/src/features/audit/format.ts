// Como mostrar o "antes" e o "depois" de cada campo da auditoria.
//
// O backend guarda os campos do DTO de resposta como vieram (texto, número, objeto,
// lista), sem saber como a tela quer mostrar. Aqui eles viram texto curto: nomes no
// lugar de objetos, "sim/não" no lugar de true/false, dinheiro em reais. O que não
// tem regra aparece como JSON, para nada ficar escondido.

import { formatMoney } from "@/lib/format";

/** Nome em português dos campos mais comuns; o resto aparece com o nome técnico. */
const FIELD_LABELS: Record<string, string> = {
  name: "Nome",
  description: "Descrição",
  address: "Endereço",
  active: "Ativo",
  email: "E-mail",
  role: "Perfil",
  units: "Unidades",
  cnpj: "CNPJ",
  contactName: "Contato",
  phone: "Telefone",
  category: "Categoria",
  measureUnit: "Medida",
  defaultSupplier: "Fornecedor padrão",
  variants: "Variações",
  supplier: "Fornecedor",
  items: "Itens",
  notes: "Observação",
  status: "Situação",
  totalCents: "Total",
  minimum: "Mínimo",
  stockSummaryEnabled: "Resumo por e-mail",
};

export function fieldLabel(field: string): string {
  return FIELD_LABELS[field] ?? field;
}

type JsonObject = Record<string, unknown>;

function isObject(value: unknown): value is JsonObject {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

/** Um objeto vira o nome dele; com preço ou quantidade, junta o valor. */
function formatObject(value: JsonObject): string {
  if (isObject(value.ingredient) && typeof value.ingredient.name === "string") {
    return `${value.ingredient.name} ${value.quantity ?? ""} ${value.measureUnit ?? ""}`.trim();
  }
  if (typeof value.name === "string" && typeof value.priceCents === "number") {
    return `${value.name} (${formatMoney(value.priceCents)})`;
  }
  if (typeof value.name === "string") {
    return value.name;
  }
  return JSON.stringify(value);
}

export function formatAuditValue(field: string, value: unknown): string {
  if (value === null || value === undefined || value === "") {
    return "vazio";
  }
  if (typeof value === "boolean") {
    return value ? "sim" : "não";
  }
  if (field.endsWith("Cents") && typeof value === "number") {
    return formatMoney(value);
  }
  if (Array.isArray(value)) {
    return value.length === 0
      ? "nenhum"
      : value.map((item) => formatAuditValue(field, item)).join(", ");
  }
  if (isObject(value)) {
    return formatObject(value);
  }
  return String(value);
}
