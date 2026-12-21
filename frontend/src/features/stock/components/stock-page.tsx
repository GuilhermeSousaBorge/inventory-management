"use client";

// Tela de estoque: saldo de cada ingrediente na unidade escolhida.
//
// Qualquer perfil consulta. Admin e gerente veem, em cada linha, os botões de
// estoque mínimo, perda, ajuste e transferência. "Só abaixo do mínimo" vira a lista
// de reposição da loja.

import { ArrowLeftRight, ClipboardCheck, Gauge, Trash2 } from "lucide-react";
import { useEffect, useState } from "react";
import { PageHeader } from "@/components/resource/page-header";
import { Pagination } from "@/components/resource/pagination";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { useMe } from "@/features/auth/hooks";
import { can } from "@/features/auth/permissions";
import {
  useCategoryOptions,
  useMeasureUnits,
} from "@/features/ingredients/hooks";
import { UnitSelect } from "@/features/units/components/unit-select";
import { useSelectedUnit } from "@/features/units/hooks";
import { formatQuantity } from "@/lib/format";
import type { StockItem } from "../api";
import { useStock } from "../hooks";
import { type StockAction, StockActionDialog } from "./stock-action-dialog";

const ACTIONS: { action: StockAction; label: string; icon: typeof Gauge }[] = [
  { action: "minimum", label: "Estoque mínimo de", icon: Gauge },
  { action: "loss", label: "Registrar perda de", icon: Trash2 },
  { action: "adjustment", label: "Ajustar", icon: ClipboardCheck },
  { action: "transfer", label: "Transferir", icon: ArrowLeftRight },
];

export function StockPage() {
  const { data: me } = useMe();
  const unit = useSelectedUnit();
  const categories = useCategoryOptions();
  const measureUnits = useMeasureUnits();
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [belowMinimum, setBelowMinimum] = useState(false);
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<{
    item: StockItem;
    action: StockAction;
  } | null>(null);
  const canOperate = me ? can.operateStock(me.role) : false;

  // espera 300 ms sem digitação antes de buscar (mesma regra das telas de cadastro)
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(search);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const stock = useStock(unit.unitId, {
    search: debouncedSearch,
    categoryId,
    belowMinimum: belowMinimum || undefined,
    page,
  });

  function symbolOf(code: StockItem["measureUnit"]) {
    return (
      measureUnits.data?.find((measure) => measure.code === code)?.symbol ??
      code
    );
  }

  const rows = stock.data?.content;
  return (
    <section className="space-y-4">
      <PageHeader
        title="Estoque"
        description="Quanto há de cada ingrediente na unidade. O saldo só muda por movimentação."
      />
      <div className="flex flex-col gap-3 sm:flex-row sm:flex-wrap sm:items-center">
        <UnitSelect
          units={unit.units}
          value={unit.unitId}
          onChange={(id) => {
            unit.setUnitId(id);
            setPage(0);
          }}
        />
        <Input
          type="search"
          aria-label="Buscar"
          placeholder="Buscar ingrediente"
          className="sm:max-w-xs"
          value={search}
          onChange={(event) => setSearch(event.target.value)}
        />
        <NativeSelect
          aria-label="Filtrar por categoria"
          className="w-48"
          value={categoryId}
          onChange={(event) => {
            setCategoryId(event.target.value);
            setPage(0);
          }}
        >
          <option value="">Todas as categorias</option>
          {categories.data?.content.map((category) => (
            <option key={category.id} value={category.id}>
              {category.name}
            </option>
          ))}
        </NativeSelect>
        <label className="flex items-center gap-2 text-sm">
          <input
            type="checkbox"
            className="size-4 accent-primary"
            checked={belowMinimum}
            onChange={(event) => {
              setBelowMinimum(event.target.checked);
              setPage(0);
            }}
          />
          Só abaixo do mínimo
        </label>
      </div>
      {!unit.isLoading && unit.units.length === 0 && (
        <p className="text-muted-foreground">Você não tem unidade ativa.</p>
      )}
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Ingrediente</TableHead>
            <TableHead>Categoria</TableHead>
            <TableHead className="text-right">Saldo</TableHead>
            <TableHead className="text-right">Mínimo</TableHead>
            <TableHead>Situação</TableHead>
            {canOperate && (
              <TableHead className="text-right">
                <span className="sr-only">Ações</span>
              </TableHead>
            )}
          </TableRow>
        </TableHeader>
        <TableBody>
          {stock.isLoading && (
            <TableRow>
              <TableCell colSpan={6} className="text-muted-foreground">
                Carregando...
              </TableCell>
            </TableRow>
          )}
          {rows?.length === 0 && (
            <TableRow>
              <TableCell colSpan={6} className="text-muted-foreground">
                Nenhum ingrediente encontrado.
              </TableCell>
            </TableRow>
          )}
          {rows?.map((item) => {
            const symbol = symbolOf(item.measureUnit);
            return (
              <TableRow key={item.ingredient.id}>
                <TableCell>
                  {item.ingredient.name}
                  {!item.ingredientActive && (
                    <span className="text-muted-foreground"> (inativo)</span>
                  )}
                </TableCell>
                <TableCell>{item.category.name}</TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatQuantity(item.quantity, symbol)}
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {item.minimumQuantity === null
                    ? "—"
                    : formatQuantity(item.minimumQuantity, symbol)}
                </TableCell>
                <TableCell>
                  <StockStatus item={item} />
                </TableCell>
                {canOperate && (
                  <TableCell className="text-right whitespace-nowrap">
                    {ACTIONS.map(({ action, label, icon: Icon }) => (
                      <Button
                        key={action}
                        variant="ghost"
                        size="icon-sm"
                        aria-label={`${label} ${item.ingredient.name}`}
                        title={label.replace(/ de$/, "")}
                        onClick={() => setSelected({ item, action })}
                      >
                        <Icon />
                      </Button>
                    ))}
                  </TableCell>
                )}
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
      {stock.data && (
        <Pagination
          page={stock.data.page}
          totalPages={stock.data.totalPages}
          totalElements={stock.data.totalElements}
          onPage={setPage}
        />
      )}
      <StockActionDialog
        action={selected?.action ?? null}
        item={selected?.item}
        unitId={unit.unitId}
        symbol={selected ? symbolOf(selected.item.measureUnit) : ""}
        onClose={() => setSelected(null)}
      />
    </section>
  );
}

/**
 * Situação do saldo. Saldo negativo vem antes de "abaixo do mínimo": só os pedidos
 * deixam o saldo negativo (ADR 013), e isso quer dizer que a contagem física está
 * diferente do sistema. A saída é um ajuste de inventário.
 */
function StockStatus({ item }: { item: StockItem }) {
  if (item.needsAdjustment) {
    return (
      <Badge
        variant="destructive"
        title="Os pedidos consumiram mais do que o sistema tinha. Conte o estoque e registre um ajuste."
      >
        Precisa de ajuste
      </Badge>
    );
  }
  if (item.belowMinimum) {
    return <Badge variant="destructive">Abaixo do mínimo</Badge>;
  }
  return <Badge variant="secondary">OK</Badge>;
}
