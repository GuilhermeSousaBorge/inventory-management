"use client";

// Tela de previsão de compras (admin e gerente), uma unidade por vez.
//
// A API devolve todos os ingredientes; a tela separa em três partes: o que comprar
// (agrupado pelo fornecedor padrão), o que ainda não tem histórico e o que já está
// coberto. O botão de cada grupo abre o formulário de compra preenchido: nada é comprado
// sem a pessoa conferir e salvar.

import { ShoppingCart } from "lucide-react";
import { type ReactNode, useState } from "react";
import { PageHeader } from "@/components/resource/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { useMeasureUnits } from "@/features/ingredients/hooks";
import { PurchaseFormDialog } from "@/features/purchases/components/purchase-form-dialog";
import type { PurchaseDraft } from "@/features/purchases/schemas";
import { UnitSelect } from "@/features/units/components/unit-select";
import { useSelectedUnit } from "@/features/units/hooks";
import { formatMoney, formatQuantity } from "@/lib/format";
import { formatDay } from "@/lib/period";
import {
  DEFAULT_DAYS,
  type ForecastLine,
  groupBySupplier,
  MAX_DAYS,
  needsPurchase,
  toPurchaseDraft,
} from "../api";
import { useForecast } from "../hooks";

/** Lê os dias digitados; null enquanto o texto não é um número inteiro no intervalo. */
function parseDays(text: string): number | null {
  const days = Number(text);
  return Number.isInteger(days) && days >= 1 && days <= MAX_DAYS ? days : null;
}

export function ForecastPage() {
  const { units, unitId, setUnitId, isLoading } = useSelectedUnit();
  // o texto do campo e o último valor válido andam separados: apagar o "7" para digitar
  // "14" não pode disparar uma consulta com zero dias
  const [daysText, setDaysText] = useState(String(DEFAULT_DAYS));
  const [days, setDays] = useState(DEFAULT_DAYS);
  const [draft, setDraft] = useState<PurchaseDraft | undefined>();
  const [formOpen, setFormOpen] = useState(false);
  const forecast = useForecast(unitId, days);

  const lines = forecast.data?.lines ?? [];
  const groups = groupBySupplier(lines);
  const withoutHistory = lines.filter(
    (line) => line.suggestedQuantity === null,
  );
  const covered = lines.filter(
    (line) => line.suggestedQuantity !== null && !needsPurchase(line),
  );
  const daysInvalid = parseDays(daysText) === null;

  return (
    <section className="space-y-6">
      <PageHeader
        title="Previsão de compras"
        description="Quanto comprar para os próximos dias, pela média de uso das últimas 4 semanas."
      />
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <UnitSelect units={units} value={unitId} onChange={setUnitId} />
        <div className="flex items-center gap-2 text-sm">
          Cobrir
          <Input
            type="number"
            min={1}
            max={MAX_DAYS}
            className="w-20"
            aria-label="Dias a cobrir"
            aria-invalid={daysInvalid}
            value={daysText}
            onChange={(event) => {
              setDaysText(event.target.value);
              const parsed = parseDays(event.target.value);
              if (parsed !== null) {
                setDays(parsed);
              }
            }}
          />
          dias, contando o prazo de entrega
        </div>
      </div>
      {daysInvalid && (
        <p role="alert" className="text-sm text-destructive">
          Informe de 1 a {MAX_DAYS} dias.
        </p>
      )}
      {!isLoading && units.length === 0 && (
        <p className="text-muted-foreground">Nenhuma unidade ativa.</p>
      )}
      {forecast.error && (
        <p role="alert" className="text-sm text-destructive">
          {forecast.error.message}
        </p>
      )}
      {forecast.isLoading && (
        <p className="text-muted-foreground">Carregando...</p>
      )}
      {forecast.data && (
        <>
          <p className="text-sm text-muted-foreground">
            Uso de {formatDay(forecast.data.historyFrom)} a{" "}
            {formatDay(forecast.data.historyTo)}. Sugestão = média por dia ×{" "}
            {forecast.data.days} dias + mínimo − saldo − compras pendentes.
          </p>
          {groups.length === 0 && (
            <p>Nada a comprar para os próximos {forecast.data.days} dias.</p>
          )}
          {groups.map((group) => (
            <ForecastSection
              key={group.supplier?.id ?? "none"}
              title={group.supplier?.name ?? "Sem fornecedor padrão"}
              lines={group.lines}
            >
              <Button
                size="sm"
                // enquanto os números novos não chegam, a sugestão ainda é a dos dias antigos
                disabled={forecast.isPlaceholderData}
                onClick={() => {
                  setDraft(toPurchaseDraft(unitId, group));
                  setFormOpen(true);
                }}
              >
                <ShoppingCart /> Criar compra
              </Button>
            </ForecastSection>
          ))}
          {withoutHistory.length > 0 && (
            <ForecastSection
              title="Histórico insuficiente"
              note="Menos de 7 dias de uso nesta unidade: ainda não dá para prever."
              lines={withoutHistory}
            />
          )}
          {covered.length > 0 && (
            <details>
              <summary className="cursor-pointer text-sm">
                Já cobertos ({covered.length})
              </summary>
              <div className="mt-3">
                <ForecastTable lines={covered} />
              </div>
            </details>
          )}
        </>
      )}
      <PurchaseFormDialog
        open={formOpen}
        onOpenChange={setFormOpen}
        draft={draft}
        units={units}
        defaultUnitId={unitId}
      />
    </section>
  );
}

type SectionProps = {
  title: string;
  note?: string;
  lines: ForecastLine[];
  children?: ReactNode;
};

function ForecastSection({ title, note, lines, children }: SectionProps) {
  return (
    <section aria-label={title} className="space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">{title}</h2>
        {children}
      </div>
      {note && <p className="text-sm text-muted-foreground">{note}</p>}
      <ForecastTable lines={lines} />
    </section>
  );
}

function ForecastTable({ lines }: { lines: ForecastLine[] }) {
  const measureUnits = useMeasureUnits();

  function quantity(line: ForecastLine, amount: number | null) {
    if (amount === null) {
      return "—";
    }
    const symbol = measureUnits.data?.find(
      (measure) => measure.code === line.measureUnit,
    )?.symbol;
    return formatQuantity(amount, symbol ?? line.measureUnit);
  }

  return (
    <Table>
      <TableHeader>
        <TableRow>
          <TableHead>Ingrediente</TableHead>
          <TableHead className="text-right">Média por dia</TableHead>
          <TableHead className="text-right">Saldo</TableHead>
          <TableHead className="text-right">Mínimo</TableHead>
          <TableHead className="text-right">A caminho</TableHead>
          <TableHead className="text-right">Comprar</TableHead>
          <TableHead className="text-right">Custo estimado</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {lines.map((line) => (
          <TableRow key={line.ingredient.id}>
            <TableCell>
              {line.ingredient.name}
              {line.needsAdjustment && (
                <Badge variant="destructive" className="ml-2">
                  Precisa de ajuste
                </Badge>
              )}
            </TableCell>
            <TableCell className="text-right tabular-nums">
              {quantity(line, line.dailyAverage)}
            </TableCell>
            <TableCell className="text-right tabular-nums">
              {quantity(line, line.balance)}
            </TableCell>
            <TableCell className="text-right tabular-nums">
              {quantity(line, line.minimumQuantity)}
            </TableCell>
            <TableCell className="text-right tabular-nums">
              {quantity(line, line.pendingQuantity)}
            </TableCell>
            <TableCell className="text-right font-medium tabular-nums">
              {quantity(line, line.suggestedQuantity)}
            </TableCell>
            <TableCell className="text-right tabular-nums">
              {line.estimatedCostCents === null
                ? "—"
                : formatMoney(line.estimatedCostCents)}
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}
