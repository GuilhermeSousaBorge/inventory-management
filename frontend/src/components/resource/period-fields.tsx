"use client";

// Dois campos de data (de / até) usados nos filtros por período. Os dois dias entram
// no período; o backend recusa início depois do fim e mais de 366 dias (INVALID_PERIOD).

import { useId } from "react";
import { Input } from "@/components/ui/input";
import type { Period } from "@/lib/period";

type Props = {
  value: Period;
  onChange: (period: Period) => void;
};

export function PeriodFields({ value, onChange }: Props) {
  // useId: ids únicos mesmo com dois filtros de período na mesma tela
  const id = useId();
  return (
    <div className="flex items-center gap-2 text-sm">
      <label htmlFor={`${id}-from`} className="text-muted-foreground">
        De
      </label>
      <Input
        id={`${id}-from`}
        type="date"
        aria-label="Data inicial"
        className="w-40"
        value={value.from}
        max={value.to || undefined}
        onChange={(event) => onChange({ ...value, from: event.target.value })}
      />
      <label htmlFor={`${id}-to`} className="text-muted-foreground">
        até
      </label>
      <Input
        id={`${id}-to`}
        type="date"
        aria-label="Data final"
        className="w-40"
        value={value.to}
        min={value.from || undefined}
        onChange={(event) => onChange({ ...value, to: event.target.value })}
      />
    </div>
  );
}
