// Datas dos filtros por período (relatórios, auditoria e movimentações).
//
// Os relatórios e a auditoria recebem dias ("2026-12-01"), e o backend aplica o fuso da
// pizzaria (app.time-zone). As movimentações recebem instantes com fuso; para elas,
// dayStart() monta a meia-noite no fuso de São Paulo.
//
// "Hoje" também é o de São Paulo, e não o do navegador nem o UTC: às 22h do dia 21 em
// São Paulo já é dia 22 em UTC, e o relatório "de hoje" mostraria o dia errado.

export const PIZZERIA_TIME_ZONE = "America/Sao_Paulo";

/**
 * Deslocamento de São Paulo em relação ao UTC. O Brasil não tem horário de verão desde
 * 2019, então ele é fixo; se voltar a ter, este é o único lugar a mudar.
 */
const PIZZERIA_OFFSET = "-03:00";

/** Mesmo padrão do backend: os últimos 30 dias, contando hoje. */
export const DEFAULT_PERIOD_DAYS = 30;

const isoDay = new Intl.DateTimeFormat("en-CA", {
  timeZone: PIZZERIA_TIME_ZONE,
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

const dayFormat = new Intl.DateTimeFormat("pt-BR", {
  timeZone: "UTC",
  dateStyle: "short",
});

/** Dia de um instante no fuso da pizzaria, como "2026-12-21" (o en-CA já escreve assim). */
export function toIsoDay(instant: Date): string {
  return isoDay.format(instant);
}

export function today(now: Date = new Date()): string {
  return toIsoDay(now);
}

/** O dia n dias antes de um dia "AAAA-MM-DD". Conta em UTC para não sofrer com fuso. */
export function minusDays(day: string, days: number): string {
  const date = new Date(`${day}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() - days);
  return date.toISOString().slice(0, 10);
}

export type Period = { from: string; to: string };

export function defaultPeriod(now: Date = new Date()): Period {
  const to = today(now);
  return { from: minusDays(to, DEFAULT_PERIOD_DAYS - 1), to };
}

/** Meia-noite do dia, no fuso da pizzaria, no formato que a API de movimentações aceita. */
export function dayStart(day: string): string {
  return `${day}T00:00:00${PIZZERIA_OFFSET}`;
}

/** "2026-12-21" vira "21/12/2026". */
export function formatDay(day: string): string {
  return dayFormat.format(new Date(`${day}T00:00:00Z`));
}
