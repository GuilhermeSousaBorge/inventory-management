"use client";

// Histórico de movimentações da unidade escolhida, do mais novo para o mais antigo.
// Só leitura: movimento errado se corrige com um ajuste, nunca editando o histórico.
//
// O filtro de período (F4, RF06) é opcional: vazio mostra tudo. A API recebe instantes,
// então o dia escolhido vira a meia-noite no fuso da pizzaria, e o fim vai até a
// meia-noite do dia seguinte (o último dia entra inteiro).

import { useState } from "react";
import { PageHeader } from "@/components/resource/page-header";
import { Pagination } from "@/components/resource/pagination";
import { PeriodFields } from "@/components/resource/period-fields";
import { NativeSelect } from "@/components/ui/native-select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { useMeasureUnits } from "@/features/ingredients/hooks";
import { UnitSelect } from "@/features/units/components/unit-select";
import { useSelectedUnit } from "@/features/units/hooks";
import { formatDateTime, formatQuantity, shortId } from "@/lib/format";
import { dayStart, minusDays, type Period } from "@/lib/period";
import { cn } from "@/lib/utils";
import { type Movement, type MovementType, movementLabels } from "../api";
import { useMovements } from "../hooks";

/**
 * Texto da coluna "Detalhe": a outra loja da transferência, o pedido (baixa, estorno e
 * descarte de pedido cancelado) e o motivo, quando há. O pedido aparece pelos 8 primeiros
 * caracteres do id, o mesmo código mostrado na tela de pedidos.
 */
function detailOf(movement: Movement) {
  const parts: string[] = [];
  if (movement.orderId) {
    parts.push(`pedido ${shortId(movement.orderId)}`);
  }
  if (movement.type === "TRANSFER_OUT" && movement.counterpartUnit) {
    parts.push(`para ${movement.counterpartUnit.name}`);
  }
  if (movement.type === "TRANSFER_IN" && movement.counterpartUnit) {
    parts.push(`de ${movement.counterpartUnit.name}`);
  }
  if (movement.reason) {
    parts.push(movement.reason);
  }
  return parts.join(" · ");
}

export function MovementsPage() {
  const unit = useSelectedUnit();
  const measureUnits = useMeasureUnits();
  const [type, setType] = useState<MovementType | "">("");
  const [page, setPage] = useState(0);
  const [period, setPeriod] = useState<Period>({ from: "", to: "" });
  const movements = useMovements(unit.unitId, {
    type,
    page,
    from: period.from ? dayStart(period.from) : undefined,
    to: period.to ? dayStart(minusDays(period.to, -1)) : undefined,
  });

  function symbolOf(code: Movement["measureUnit"]) {
    return (
      measureUnits.data?.find((measure) => measure.code === code)?.symbol ??
      code
    );
  }

  const rows = movements.data?.content;
  return (
    <section className="space-y-4">
      <PageHeader
        title="Movimentações"
        description="Toda entrada e saída de estoque, com quem fez e quando."
      />
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <UnitSelect
          units={unit.units}
          value={unit.unitId}
          onChange={(id) => {
            unit.setUnitId(id);
            setPage(0);
          }}
        />
        <NativeSelect
          aria-label="Filtrar por tipo"
          className="w-56"
          value={type}
          onChange={(event) => {
            setType(event.target.value as MovementType | "");
            setPage(0);
          }}
        >
          <option value="">Todos os tipos</option>
          {Object.entries(movementLabels).map(([code, label]) => (
            <option key={code} value={code}>
              {label}
            </option>
          ))}
        </NativeSelect>
        <PeriodFields
          value={period}
          onChange={(value) => {
            setPeriod(value);
            setPage(0);
          }}
        />
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Quando</TableHead>
            <TableHead>Tipo</TableHead>
            <TableHead>Ingrediente</TableHead>
            <TableHead className="text-right">Quantidade</TableHead>
            <TableHead className="text-right">Saldo depois</TableHead>
            <TableHead>Detalhe</TableHead>
            <TableHead>Quem</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {movements.isLoading && (
            <TableRow>
              <TableCell colSpan={7} className="text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {rows?.length === 0 && (
            <TableRow>
              <TableCell colSpan={7} className="text-muted-foreground">
                Nenhuma movimentação.
              </TableCell>
            </TableRow>
          )}
          {rows?.map((movement) => {
            const symbol = symbolOf(movement.measureUnit);
            return (
              <TableRow key={movement.id}>
                <TableCell className="whitespace-nowrap">
                  {formatDateTime(movement.createdAt)}
                </TableCell>
                <TableCell>{movementLabels[movement.type]}</TableCell>
                <TableCell>{movement.ingredient.name}</TableCell>
                <TableCell
                  className={cn(
                    "text-right tabular-nums",
                    movement.quantity < 0
                      ? "text-destructive"
                      : "text-emerald-700",
                  )}
                >
                  {movement.quantity > 0 ? "+" : ""}
                  {formatQuantity(movement.quantity, symbol)}
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatQuantity(movement.balanceAfter, symbol)}
                </TableCell>
                <TableCell className="text-muted-foreground">
                  {detailOf(movement)}
                </TableCell>
                <TableCell>{movement.createdBy.name}</TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
      {movements.data && (
        <Pagination
          page={movements.data.page}
          totalPages={movements.data.totalPages}
          totalElements={movements.data.totalElements}
          onPage={setPage}
        />
      )}
    </section>
  );
}
