"use client";

// Criar ou editar um fornecedor. Campos vazios são enviados como "" e o backend os
// guarda como "não informado" (null).

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { useSaveResource } from "@/components/resource/hooks";
import { TextField } from "@/components/resource/text-field";
import { Form } from "@/components/ui/form";
import { SUPPLIERS_KEY, type Supplier, suppliersApi } from "../api";
import { type SupplierFormValues, supplierSchema } from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  supplier?: Supplier;
};

export function SupplierFormDialog({ open, onOpenChange, supplier }: Props) {
  const save = useSaveResource(SUPPLIERS_KEY, suppliersApi);
  const form = useForm<SupplierFormValues>({
    resolver: zodResolver(supplierSchema),
    defaultValues: {
      name: "",
      cnpj: "",
      contactName: "",
      phone: "",
      email: "",
    },
  });

  useEffect(() => {
    if (open) {
      form.reset({
        name: supplier?.name ?? "",
        cnpj: supplier?.cnpj ?? "",
        contactName: supplier?.contactName ?? "",
        phone: supplier?.phone ?? "",
        email: supplier?.email ?? "",
      });
    }
  }, [open, supplier, form]);

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(
      { id: supplier?.id, input: values },
      {
        onSuccess: () => {
          toast.success(
            supplier ? "Fornecedor atualizado" : "Fornecedor criado",
          );
          onOpenChange(false);
        },
        onError: (error) =>
          showApiError(form, error, {
            INVALID_CNPJ: "cnpj",
            SUPPLIER_CNPJ_TAKEN: "cnpj",
            INVALID_EMAIL: "email",
          }),
      },
    ),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={supplier ? "Editar fornecedor" : "Novo fornecedor"}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField control={form.control} name="name" label="Nome" />
        <TextField
          control={form.control}
          name="cnpj"
          label="CNPJ (opcional)"
          placeholder="00.000.000/0000-00"
        />
        <TextField
          control={form.control}
          name="contactName"
          label="Contato (opcional)"
        />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField
            control={form.control}
            name="phone"
            label="Telefone (opcional)"
            type="tel"
          />
          <TextField
            control={form.control}
            name="email"
            label="E-mail (opcional)"
            type="email"
          />
        </div>
      </Form>
    </FormDialog>
  );
}
