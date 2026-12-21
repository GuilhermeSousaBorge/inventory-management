"use client";

// Seletor de unidade usado no topo das telas de estoque, movimentações e compras.

import { NativeSelect } from "@/components/ui/native-select";
import type { Unit } from "../api";

type Props = {
  units: Unit[];
  value: string;
  onChange: (unitId: string) => void;
  /** Texto de uma opção vazia ("Todas as unidades"); sem ele, é obrigatório escolher. */
  emptyLabel?: string;
};

export function UnitSelect({ units, value, onChange, emptyLabel }: Props) {
  return (
    <NativeSelect
      aria-label="Unidade"
      className="w-56"
      value={value}
      onChange={(event) => onChange(event.target.value)}
    >
      {emptyLabel !== undefined && <option value="">{emptyLabel}</option>}
      {units.map((unit) => (
        <option key={unit.id} value={unit.id}>
          {unit.name}
        </option>
      ))}
    </NativeSelect>
  );
}
