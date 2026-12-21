"use client";

// Quantidade + medida, usados em todo formulário de estoque e de compra.
//
// A medida começa na do ingrediente, mas a pessoa pode trocar por outra da mesma
// grandeza (o ingrediente está em kg e ela pesou em g). As de outra grandeza nem
// aparecem; o backend recusaria com INCOMPATIBLE_UNITS de qualquer jeito.

import type { FieldValues, Path, UseFormReturn } from "react-hook-form";
import {
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import type { MeasureUnitCode } from "@/features/ingredients/api";
import { useMeasureUnits } from "@/features/ingredients/hooks";

type Props<T extends FieldValues> = {
  form: UseFormReturn<T>;
  amountName: Path<T>;
  unitName: Path<T>;
  label: string;
  /** Medida do ingrediente: define a grandeza das opções. */
  measureUnit: MeasureUnitCode;
};

export function QuantityFields<T extends FieldValues>({
  form,
  amountName,
  unitName,
  label,
  measureUnit,
}: Props<T>) {
  const measureUnits = useMeasureUnits();
  const dimension = measureUnits.data?.find(
    (unit) => unit.code === measureUnit,
  )?.dimension;
  const options =
    measureUnits.data?.filter((unit) => unit.dimension === dimension) ?? [];

  return (
    <div className="grid grid-cols-[1fr_8rem] gap-2">
      <FormField
        control={form.control}
        name={amountName}
        render={({ field }) => (
          <FormItem>
            <FormLabel>{label}</FormLabel>
            <FormControl>
              <Input inputMode="decimal" autoComplete="off" {...field} />
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
      <FormField
        control={form.control}
        name={unitName}
        render={({ field }) => (
          <FormItem>
            <FormLabel>Medida</FormLabel>
            <FormControl>
              <NativeSelect {...field}>
                {options.map((unit) => (
                  <option key={unit.code} value={unit.code}>
                    {unit.symbol}
                  </option>
                ))}
              </NativeSelect>
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
    </div>
  );
}
