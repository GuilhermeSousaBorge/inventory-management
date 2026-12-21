"use client";

// Tela de relatórios (admin e gerente): consumo, perdas e vendas, com filtro de unidade
// ("Todas as unidades" soma as da pessoa) e de período. Uma aba por relatório; só a aba
// aberta é buscada na API.

import { useState } from "react";
import { PageHeader } from "@/components/resource/page-header";
import { PeriodFields } from "@/components/resource/period-fields";
import { Button } from "@/components/ui/button";
import { UnitSelect } from "@/features/units/components/unit-select";
import { useUnitOptions } from "@/features/units/hooks";
import { ApiError } from "@/lib/api/errors";
import { defaultPeriod, formatDay } from "@/lib/period";
import { type ReportFilters, reportsApi } from "../api";
import { useReport } from "../hooks";
import { ConsumptionTable, LossTable, SalesTable } from "./report-tables";

type ReportKind = keyof typeof reportsApi;

const TABS: { kind: ReportKind; label: string; description: string }[] = [
  {
    kind: "consumption",
    label: "Consumo",
    description:
      "Ingredientes gastos nos pedidos (baixas menos estornos), com o custo médio das compras.",
  },
  {
    kind: "losses",
    label: "Perdas",
    description:
      "Desperdício no preparo e descarte por validade, separados, com o custo de cada um.",
  },
  {
    kind: "sales",
    label: "Vendas",
    description:
      "Pedidos concluídos no período, faturamento, ticket médio e o que mais vendeu.",
  },
];

export function ReportsPage() {
  const units = useUnitOptions();
  const [tab, setTab] = useState<ReportKind>("consumption");
  const [filters, setFilters] = useState<ReportFilters>(() => ({
    unitId: "",
    ...defaultPeriod(),
  }));

  const consumption = useReport(
    "consumption",
    reportsApi.consumption,
    filters,
    tab === "consumption",
  );
  const losses = useReport(
    "losses",
    reportsApi.losses,
    filters,
    tab === "losses",
  );
  const sales = useReport("sales", reportsApi.sales, filters, tab === "sales");
  const current = { consumption, losses, sales }[tab];
  const active = TABS.find((item) => item.kind === tab);

  return (
    <section className="space-y-4">
      <PageHeader title="Relatórios" description={active?.description} />
      <div role="tablist" aria-label="Relatórios" className="flex gap-1">
        {TABS.map((item) => (
          <Button
            key={item.kind}
            role="tab"
            aria-selected={tab === item.kind}
            variant={tab === item.kind ? "default" : "outline"}
            size="sm"
            onClick={() => setTab(item.kind)}
          >
            {item.label}
          </Button>
        ))}
      </div>
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <UnitSelect
          units={units.data?.content ?? []}
          value={filters.unitId}
          emptyLabel="Todas as unidades"
          onChange={(unitId) => setFilters({ ...filters, unitId })}
        />
        <PeriodFields
          value={filters}
          onChange={(period) => setFilters({ ...filters, ...period })}
        />
      </div>
      {current.error instanceof ApiError && (
        <p role="alert" className="text-sm text-destructive">
          {current.error.message}
        </p>
      )}
      {current.isLoading && (
        <p className="text-muted-foreground">Carregando...</p>
      )}
      {current.data && (
        <p className="text-sm text-muted-foreground">
          {current.data.unit?.name ?? "Todas as unidades"}, de{" "}
          {formatDay(current.data.from)} a {formatDay(current.data.to)}
        </p>
      )}
      {tab === "consumption" && consumption.data && (
        <ConsumptionTable report={consumption.data} />
      )}
      {tab === "losses" && losses.data && <LossTable report={losses.data} />}
      {tab === "sales" && sales.data && <SalesTable report={sales.data} />}
    </section>
  );
}
