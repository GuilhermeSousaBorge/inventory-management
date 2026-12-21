"use client";

// Tabela genérica das listas de cadastro. Cada tela só descreve as colunas;
// carregamento, lista vazia, coluna de situação e ações ficam aqui.

import type { ReactNode } from "react";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";

export type Column<T> = {
  header: string;
  cell: (row: T) => ReactNode;
  className?: string;
};

type Props<T extends { id: string; active: boolean }> = {
  columns: Column<T>[];
  rows: T[] | undefined;
  isLoading: boolean;
  emptyMessage: string;
  actions?: (row: T) => ReactNode;
};

export function ResourceTable<T extends { id: string; active: boolean }>({
  columns,
  rows,
  isLoading,
  emptyMessage,
  actions,
}: Props<T>) {
  const totalColumns = columns.length + (actions ? 2 : 1);
  return (
    <Table>
      <TableHeader>
        <TableRow>
          {columns.map((column) => (
            <TableHead key={column.header} className={column.className}>
              {column.header}
            </TableHead>
          ))}
          <TableHead>Situação</TableHead>
          {actions && (
            <TableHead className="text-right">
              <span className="sr-only">Ações</span>
            </TableHead>
          )}
        </TableRow>
      </TableHeader>
      <TableBody>
        {isLoading && (
          <TableRow>
            <TableCell colSpan={totalColumns} className="text-muted-foreground">
              Carregando...
            </TableCell>
          </TableRow>
        )}
        {!isLoading && rows?.length === 0 && (
          <TableRow>
            <TableCell colSpan={totalColumns} className="text-muted-foreground">
              {emptyMessage}
            </TableCell>
          </TableRow>
        )}
        {rows?.map((row) => (
          <TableRow key={row.id} className={row.active ? "" : "opacity-60"}>
            {columns.map((column) => (
              <TableCell key={column.header} className={column.className}>
                {column.cell(row)}
              </TableCell>
            ))}
            <TableCell>
              <Badge variant={row.active ? "secondary" : "outline"}>
                {row.active ? "Ativo" : "Inativo"}
              </Badge>
            </TableCell>
            {actions && (
              <TableCell className="text-right whitespace-nowrap">
                {actions(row)}
              </TableCell>
            )}
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}
