"use client";

// Campo de texto ligado ao react-hook-form, com rótulo e mensagem de erro.
// Evita repetir o bloco FormField/FormItem/FormLabel/FormControl em todo formulário.

import type { Control, FieldValues, Path } from "react-hook-form";
import {
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";

type Props<T extends FieldValues> = {
  control: Control<T>;
  name: Path<T>;
  label: string;
  type?: "text" | "email" | "password" | "tel";
  multiline?: boolean;
  autoComplete?: string;
  placeholder?: string;
};

export function TextField<T extends FieldValues>({
  control,
  name,
  label,
  type = "text",
  multiline = false,
  autoComplete,
  placeholder,
}: Props<T>) {
  return (
    <FormField
      control={control}
      name={name}
      render={({ field }) => (
        <FormItem>
          <FormLabel>{label}</FormLabel>
          <FormControl>
            {multiline ? (
              <Textarea placeholder={placeholder} {...field} />
            ) : (
              <Input
                type={type}
                autoComplete={autoComplete}
                placeholder={placeholder}
                {...field}
              />
            )}
          </FormControl>
          <FormMessage />
        </FormItem>
      )}
    />
  );
}
