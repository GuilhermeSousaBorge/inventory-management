"use client";

// Painel de alertas de estoque da tela Início: o que está abaixo do mínimo e o que ficou
// negativo, em todas as unidades da pessoa. Os negativos vêm primeiro (o backend ordena),
// porque significam que a contagem física já não bate com o sistema.

import Link from "next/link";
import { useState } from "react";
import { Pagination } from "@/components/resource/pagination";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { useMeasureUnits } from "@/features/ingredients/hooks";
import { formatQuantity } from "@/lib/format";
import { alertKindLabels, type StockAlert } from "../api";
import { useStockAlertSummary, useStockAlerts } from "../hooks";

const PAGE_SIZE = 10;

export function StockAlertsPanel() {
  const [page, setPage] = useState(0);
  const alerts = useStockAlerts({ page, size: PAGE_SIZE });
  const summary = useStockAlertSummary();
  const measureUnits = useMeasureUnits();

  function symbolOf(code: StockAlert["measureUnit"]) {
    return (
      measureUnits.data?.find((measure) => measure.code === code)?.symbol ??
      code
    );
  }

  const rows = alerts.data?.content;
  return (
    <section aria-labelledby="stock-alerts" className="space-y-3">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h2 id="stock-alerts" className="text-lg font-semibold">
          Alertas de estoque
        </h2>
        {summary.data && summary.data.total > 0 && (
          <p className="text-sm text-muted-foreground">
            {summary.data.needsAdjustment} precisam de ajuste ·{" "}
            {summary.data.belowMinimum} abaixo do mínimo
          </p>
        )}
      </div>
      {alerts.isLoading && (
        <p className="text-muted-foreground">Carregando...</p>
      )}
      {rows?.length === 0 && (
        <p className="text-muted-foreground">
          Tudo em dia: nenhum ingrediente abaixo do mínimo ou negativo.
        </p>
      )}
      {rows && rows.length > 0 && (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Unidade</TableHead>
              <TableHead>Ingrediente</TableHead>
              <TableHead className="text-right">Saldo</TableHead>
              <TableHead className="text-right">Mínimo</TableHead>
              <TableHead>Situação</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {rows.map((alert) => {
              const symbol = symbolOf(alert.measureUnit);
              return (
                <TableRow key={`${alert.unit.id}-${alert.ingredient.id}`}>
                  <TableCell>{alert.unit.name}</TableCell>
                  <TableCell>{alert.ingredient.name}</TableCell>
                  <TableCell className="text-right tabular-nums">
                    {formatQuantity(alert.quantity, symbol)}
                  </TableCell>
                  <TableCell className="text-right tabular-nums">
                    {alert.minimumQuantity === null
                      ? "—"
                      : formatQuantity(alert.minimumQuantity, symbol)}
                  </TableCell>
                  <TableCell>
                    <Badge
                      variant={
                        alert.kind === "NEEDS_ADJUSTMENT"
                          ? "destructive"
                          : "secondary"
                      }
                    >
                      {alertKindLabels[alert.kind]}
                    </Badge>
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      )}
      {alerts.data && alerts.data.totalPages > 1 && (
        <Pagination
          page={alerts.data.page}
          totalPages={alerts.data.totalPages}
          totalElements={alerts.data.totalElements}
          onPage={setPage}
        />
      )}
      <p className="text-sm">
        <Link href="/estoque" className="underline underline-offset-4">
          Ver o estoque completo
        </Link>
      </p>
    </section>
  );
}
