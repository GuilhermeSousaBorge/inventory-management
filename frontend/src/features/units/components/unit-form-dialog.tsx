"use client";

// Criar ou editar uma unidade. Com `unit`, edita; sem, cria.

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { useSaveResource } from "@/components/resource/hooks";
import { TextField } from "@/components/resource/text-field";
import { Form } from "@/components/ui/form";
import { UNITS_KEY, type Unit, unitsApi } from "../api";
import { type UnitFormValues, unitSchema } from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  unit?: Unit;
};

export function UnitFormDialog({ open, onOpenChange, unit }: Props) {
  const save = useSaveResource(UNITS_KEY, unitsApi);
  const form = useForm<UnitFormValues>({
    resolver: zodResolver(unitSchema),
    defaultValues: { name: "", address: "" },
  });

  // reabrir a janela carrega os dados da unidade escolhida (ou limpa, para criar)
  useEffect(() => {
    if (open) {
      form.reset({ name: unit?.name ?? "", address: unit?.address ?? "" });
    }
  }, [open, unit, form]);

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(
      { id: unit?.id, input: values },
      {
        onSuccess: () => {
          toast.success(unit ? "Unidade atualizada" : "Unidade criada");
          onOpenChange(false);
        },
        onError: (error) =>
          showApiError(form, error, { UNIT_NAME_TAKEN: "name" }),
      },
    ),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={unit ? "Editar unidade" : "Nova unidade"}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField control={form.control} name="name" label="Nome" />
        <TextField
          control={form.control}
          name="address"
          label="Endereço (opcional)"
        />
      </Form>
    </FormDialog>
  );
}
