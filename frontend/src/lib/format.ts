// Formatação e leitura de números no padrão brasileiro (vírgula decimal).
//
// A API trabalha com números puros (1.5) e dinheiro em centavos (1290). A pessoa
// digita "1,5" e "12,90". Converter nos dois sentidos num lugar só evita cada tela
// inventar a sua regra.

const quantityFormat = new Intl.NumberFormat("pt-BR", {
  maximumFractionDigits: 3,
});

const moneyFormat = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
});

const dateTimeFormat = new Intl.DateTimeFormat("pt-BR", {
  dateStyle: "short",
  timeStyle: "short",
});

/** 1.5 e "kg" viram "1,5 kg". */
export function formatQuantity(amount: number, symbol: string): string {
  return `${quantityFormat.format(amount)} ${symbol}`;
}

/** 1290 centavos viram "R$ 12,90". */
export function formatMoney(cents: number): string {
  return moneyFormat.format(cents / 100);
}

export function formatDateTime(iso: string): string {
  return dateTimeFormat.format(new Date(iso));
}

/**
 * Lê um número digitado: aceita "1,5", "1.5" e "1.234,5". Devolve NaN se não for número.
 * Regra: se tem vírgula, ela é o decimal e os pontos são de milhar.
 */
export function parseDecimal(text: string): number {
  const trimmed = text.trim();
  if (trimmed === "") {
    return Number.NaN;
  }
  const normalized = trimmed.includes(",")
    ? trimmed.replaceAll(".", "").replace(",", ".")
    : trimmed;
  if (!/^-?\d+(\.\d+)?$/.test(normalized)) {
    return Number.NaN;
  }
  return Number(normalized);
}

/**
 * "12,90" vira 1290 centavos. Arredonda para o centavo mais próximo: em JavaScript
 * 12.9 * 100 dá 1290.0000000000002, e o backend espera um inteiro.
 */
export function parseMoneyToCents(text: string): number {
  const value = parseDecimal(text);
  if (Number.isNaN(value)) {
    return Number.NaN;
  }
  return Math.round(value * 100);
}

/** O contrário de parseDecimal, para preencher um campo: 1.5 vira "1,5", sem milhar. */
export function numberToText(value: number): string {
  return String(value).replace(".", ",");
}

/** O contrário de parseMoneyToCents: 2500 centavos viram "25,00". */
export function centsToText(cents: number): string {
  return (cents / 100).toFixed(2).replace(".", ",");
}

/**
 * Código curto de um id para a pessoa falar e procurar ("pedido 3f9a1c2e"). Os 8
 * primeiros caracteres de um UUID quase nunca se repetem numa loja; o id inteiro
 * continua sendo o que a API usa.
 */
export function shortId(id: string): string {
  return id.slice(0, 8);
}
