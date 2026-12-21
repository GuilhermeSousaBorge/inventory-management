"use client";

// Criar ou editar um ingrediente.
//
// Ao editar, a categoria e o fornecedor atuais entram nas opções mesmo se tiverem
// sido desativados (o backend permite manter). Ao editar, a medida só pode mudar
// dentro da mesma grandeza (kg <-> g), então as outras opções ficam desabilitadas.

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { useSaveResource } from "@/components/resource/hooks";
import { TextField } from "@/components/resource/text-field";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { NativeSelect } from "@/components/ui/native-select";
import { INGREDIENTS_KEY, type Ingredient, ingredientsApi } from "../api";
import {
  useCategoryOptions,
  useMeasureUnits,
  useSupplierOptions,
} from "../hooks";
import { type IngredientFormValues, ingredientSchema } from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  ingredient?: Ingredient;
};

type Option = { id: string; name: string };

/** Junta o item atual (talvez inativo) às opções ativas, sem repetir. */
function withCurrent(options: Option[], current: Option | null | undefined) {
  if (!current || options.some((option) => option.id === current.id)) {
    return options;
  }
  return [...options, { ...current, name: `${current.name} (inativo)` }];
}

export function IngredientFormDialog({
  open,
  onOpenChange,
  ingredient,
}: Props) {
  const save = useSaveResource(INGREDIENTS_KEY, ingredientsApi);
  const measureUnits = useMeasureUnits();
  const categories = useCategoryOptions();
  const suppliers = useSupplierOptions();
  const form = useForm<IngredientFormValues>({
    resolver: zodResolver(ingredientSchema),
    defaultValues: {
      name: "",
      categoryId: "",
      measureUnit: "KG",
      defaultSupplierId: "",
      description: "",
    },
  });

  useEffect(() => {
    if (open) {
      form.reset({
        name: ingredient?.name ?? "",
        categoryId: ingredient?.category.id ?? "",
        measureUnit: ingredient?.measureUnit ?? "KG",
        defaultSupplierId: ingredient?.defaultSupplier?.id ?? "",
        description: ingredient?.description ?? "",
      });
    }
  }, [open, ingredient, form]);

  const currentDimension = measureUnits.data?.find(
    (unit) => unit.code === ingredient?.measureUnit,
  )?.dimension;
  const categoryOptions = withCurrent(
    categories.data?.content ?? [],
    ingredient?.category,
  );
  const supplierOptions = withCurrent(
    suppliers.data?.content ?? [],
    ingredient?.defaultSupplier,
  );

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(
      {
        id: ingredient?.id,
        input: {
          ...values,
          defaultSupplierId: values.defaultSupplierId || undefined,
        },
      },
      {
        onSuccess: () => {
          toast.success(
            ingredient ? "Ingrediente atualizado" : "Ingrediente criado",
          );
          onOpenChange(false);
        },
        onError: (error) =>
          showApiError(form, error, {
            INGREDIENT_NAME_TAKEN: "name",
            INVALID_CATEGORY: "categoryId",
            INVALID_SUPPLIER: "defaultSupplierId",
            INCOMPATIBLE_UNITS: "measureUnit",
          }),
      },
    ),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={ingredient ? "Editar ingrediente" : "Novo ingrediente"}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField control={form.control} name="name" label="Nome" />
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField
            control={form.control}
            name="categoryId"
            render={({ field }) => (
              <FormItem>
                <FormLabel>Categoria</FormLabel>
                <FormControl>
                  <NativeSelect {...field}>
                    <option value="">Escolha...</option>
                    {categoryOptions.map((category) => (
                      <option key={category.id} value={category.id}>
                        {category.name}
                      </option>
                    ))}
                  </NativeSelect>
                </FormControl>
                <FormMessage />
              </FormItem>
            )}
          />
          <FormField
            control={form.control}
            name="measureUnit"
            render={({ field }) => (
              <FormItem>
                <FormLabel>Medida</FormLabel>
                <FormControl>
                  <NativeSelect {...field}>
                    {measureUnits.data?.map((unit) => (
                      <option
                        key={unit.code}
                        value={unit.code}
                        disabled={
                          currentDimension !== undefined &&
                          unit.dimension !== currentDimension
                        }
                      >
                        {unit.label} ({unit.symbol})
                      </option>
                    ))}
                  </NativeSelect>
                </FormControl>
                <FormMessage />
              </FormItem>
            )}
          />
        </div>
        <FormField
          control={form.control}
          name="defaultSupplierId"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Fornecedor padrão (opcional)</FormLabel>
              <FormControl>
                <NativeSelect {...field}>
                  <option value="">Nenhum</option>
                  {supplierOptions.map((supplier) => (
                    <option key={supplier.id} value={supplier.id}>
                      {supplier.name}
                    </option>
                  ))}
                </NativeSelect>
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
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
