"use client";

// As três tabelas dos relatórios. Cada uma recebe o relatório pronto da API e só
// formata: quantidades na medida do ingrediente, dinheiro em reais.
//
// Custo "—" quer dizer que o ingrediente nunca foi comprado até o fim do período, então
// não há custo médio para calcular; nesse caso o total avisa que está incompleto.

import type { ReactNode } from "react";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { useMeasureUnits } from "@/features/ingredients/hooks";
import { formatMoney, formatQuantity } from "@/lib/format";
import type { ConsumptionReport, LossReport, SalesReport } from "../api";

type MeasureCode = ConsumptionReport["lines"][number]["measureUnit"];

function useSymbol() {
  const measureUnits = useMeasureUnits();
  return (code: MeasureCode) =>
    measureUnits.data?.find((measure) => measure.code === code)?.symbol ?? code;
}

function cost(cents: number | null | undefined) {
  return cents === null || cents === undefined ? "—" : formatMoney(cents);
}

/** Cartão de total no topo de cada relatório. */
function Total({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="rounded-lg border p-4">
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="text-2xl font-semibold tabular-nums">{children}</p>
    </div>
  );
}

function MissingCostNote({ show }: { show: boolean }) {
  if (!show) {
    return null;
  }
  return (
    <p className="text-sm text-muted-foreground">
      Total incompleto: há ingredientes sem compra recebida, então sem custo
      médio (aparecem com —).
    </p>
  );
}

function EmptyRow({ columns }: { columns: number }) {
  return (
    <TableRow>
      <TableCell colSpan={columns} className="text-muted-foreground">
        Nada no período.
      </TableCell>
    </TableRow>
  );
}

export function ConsumptionTable({ report }: { report: ConsumptionReport }) {
  const symbolOf = useSymbol();
  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-3">
        <Total label="Custo do consumo">
          {formatMoney(report.totalCostCents)}
        </Total>
      </div>
      <MissingCostNote show={report.missingCost} />
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Ingrediente</TableHead>
            <TableHead className="text-right">Consumido</TableHead>
            <TableHead className="text-right">Custo</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {report.lines.length === 0 && <EmptyRow columns={3} />}
          {report.lines.map((line) => (
            <TableRow key={line.ingredient.id}>
              <TableCell>{line.ingredient.name}</TableCell>
              <TableCell className="text-right tabular-nums">
                {formatQuantity(line.quantity, symbolOf(line.measureUnit))}
              </TableCell>
              <TableCell className="text-right tabular-nums">
                {cost(line.costCents)}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}

export function LossTable({ report }: { report: LossReport }) {
  const symbolOf = useSymbol();
  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-3">
        <Total label="Desperdício">{formatMoney(report.wasteCostCents)}</Total>
        <Total label="Descarte por validade">
          {formatMoney(report.spoilageCostCents)}
        </Total>
        <Total label="Total perdido">
          {formatMoney(report.wasteCostCents + report.spoilageCostCents)}
        </Total>
      </div>
      <MissingCostNote show={report.missingCost} />
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Ingrediente</TableHead>
            <TableHead className="text-right">Desperdício</TableHead>
            <TableHead className="text-right">Custo</TableHead>
            <TableHead className="text-right">Descarte</TableHead>
            <TableHead className="text-right">Custo</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {report.lines.length === 0 && <EmptyRow columns={5} />}
          {report.lines.map((line) => {
            const symbol = symbolOf(line.measureUnit);
            return (
              <TableRow key={line.ingredient.id}>
                <TableCell>{line.ingredient.name}</TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatQuantity(line.wasteQuantity, symbol)}
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {cost(line.wasteCostCents)}
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatQuantity(line.spoilageQuantity, symbol)}
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {cost(line.spoilageCostCents)}
                </TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
    </div>
  );
}

export function SalesTable({ report }: { report: SalesReport }) {
  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-3">
        <Total label="Faturamento">{formatMoney(report.revenueCents)}</Total>
        <Total label="Pedidos concluídos">{report.completedOrders}</Total>
        <Total label="Ticket médio">
          {formatMoney(report.averageTicketCents)}
        </Total>
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Produto</TableHead>
            <TableHead>Variação</TableHead>
            <TableHead className="text-right">Vendidos</TableHead>
            <TableHead className="text-right">Faturamento</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {report.lines.length === 0 && <EmptyRow columns={4} />}
          {report.lines.map((line) => (
            <TableRow key={line.variantId}>
              <TableCell>{line.productName}</TableCell>
              <TableCell>{line.variantName}</TableCell>
              <TableCell className="text-right tabular-nums">
                {line.quantity}
              </TableCell>
              <TableCell className="text-right tabular-nums">
                {formatMoney(line.revenueCents)}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}
