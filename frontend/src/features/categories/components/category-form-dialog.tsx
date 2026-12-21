"use client";

// Criar ou editar uma categoria. Com `category`, edita; sem, cria.

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { useSaveResource } from "@/components/resource/hooks";
import { TextField } from "@/components/resource/text-field";
import { Form } from "@/components/ui/form";
import { CATEGORIES_KEY, type Category, categoriesApi } from "../api";
import { type CategoryFormValues, categorySchema } from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  category?: Category;
};

export function CategoryFormDialog({ open, onOpenChange, category }: Props) {
  const save = useSaveResource(CATEGORIES_KEY, categoriesApi);
  const form = useForm<CategoryFormValues>({
    resolver: zodResolver(categorySchema),
    defaultValues: { name: "", description: "" },
  });

  useEffect(() => {
    if (open) {
      form.reset({
        name: category?.name ?? "",
        description: category?.description ?? "",
      });
    }
  }, [open, category, form]);

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(
      { id: category?.id, input: values },
      {
        onSuccess: () => {
          toast.success(category ? "Categoria atualizada" : "Categoria criada");
          onOpenChange(false);
        },
        onError: (error) =>
          showApiError(form, error, { CATEGORY_NAME_TAKEN: "name" }),
      },
    ),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={category ? "Editar categoria" : "Nova categoria"}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField control={form.control} name="name" label="Nome" />
        <TextField
          control={form.control}
          name="description"
          label="Descrição (opcional)"
          multiline
        />
      </Form>
    </FormDialog>
  );
}
