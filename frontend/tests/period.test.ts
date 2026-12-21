// Datas dos filtros: "hoje" é o de São Paulo, e os dias são contados sem sofrer com fuso.

import { describe, expect, it } from "vitest";
import {
  dayStart,
  defaultPeriod,
  formatDay,
  minusDays,
  today,
} from "@/lib/period";

describe("period", () => {
  it("usa o dia de São Paulo, mesmo quando em UTC já é o dia seguinte", () => {
    // 22/12 às 01h UTC = 21/12 às 22h em São Paulo
    expect(today(new Date("2026-12-22T01:00:00Z"))).toBe("2026-12-21");
  });

  it("padrão: os últimos 30 dias, contando hoje", () => {
    expect(defaultPeriod(new Date("2026-12-21T15:00:00Z"))).toEqual({
      from: "2026-11-22",
      to: "2026-12-21",
    });
  });

  it("conta dias atravessando mês e ano", () => {
    expect(minusDays("2026-01-01", 1)).toBe("2025-12-31");
    expect(minusDays("2026-02-28", -1)).toBe("2026-03-01");
  });

  it("monta a meia-noite no fuso da pizzaria e mostra no formato brasileiro", () => {
    expect(dayStart("2026-12-01")).toBe("2026-12-01T00:00:00-03:00");
    expect(formatDay("2026-12-01")).toBe("01/12/2026");
  });
});
