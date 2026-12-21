"use client";

// Criar ou editar uma compra pendente: unidade, fornecedor, observação e itens.
//
// Os itens são uma lista dinâmica (useFieldArray do react-hook-form): cada linha tem
// ingrediente, quantidade com medida e o valor total do item (o que está na nota).
// Ao trocar o ingrediente, a medida volta para a dele.
//
// Com "draft", a compra nova abre preenchida (é o que a tela de previsão faz). Continua
// sendo um rascunho: nada é gravado até a pessoa salvar.
//
// A unidade só é escolhida ao criar: o backend não deixa mudar depois.

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, X } from "lucide-react";
import { useEffect } from "react";
import { useFieldArray, useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { TextField } from "@/components/resource/text-field";
import { Button } from "@/components/ui/button";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { FORECAST_KEY } from "@/features/forecast/api";
import { INGREDIENTS_KEY, ingredientsApi } from "@/features/ingredients/api";
import { useSupplierOptions } from "@/features/ingredients/hooks";
import { MOVEMENTS_KEY, STOCK_KEY } from "@/features/stock/api";
import { QuantityFields } from "@/features/stock/components/quantity-fields";
import type { Unit } from "@/features/units/api";
import {
  centsToText,
  formatMoney,
  numberToText,
  parseDecimal,
  parseMoneyToCents,
} from "@/lib/format";
import { PURCHASES_KEY, type Purchase, purchasesApi } from "../api";
import {
  type PurchaseDraft,
  type PurchaseFormValues,
  purchaseSchema,
} from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  purchase?: Purchase;
  draft?: PurchaseDraft;
  units: Unit[];
  defaultUnitId: string;
};

type Option = { id: string; name: string };

const INGREDIENT_OPTIONS = { active: true, size: 100 };

/** Mesma ideia do formulário de ingrediente: o item atual entra mesmo se inativo. */
function withCurrent(options: Option[], current: Option[]) {
  const missing = current.filter(
    (item) => !options.some((option) => option.id === item.id),
  );
  return [
    ...options,
    ...missing.map((item) => ({ ...item, name: `${item.name} (inativo)` })),
  ];
}

function emptyItem(): PurchaseFormValues["items"][number] {
  return { ingredientId: "", amount: "", unit: "KG", total: "" };
}

export function PurchaseFormDialog({
  open,
  onOpenChange,
  purchase,
  draft,
  units,
  defaultUnitId,
}: Props) {
  const queryClient = useQueryClient();
  const suppliers = useSupplierOptions();
  const ingredients = useQuery({
    queryKey: [INGREDIENTS_KEY, INGREDIENT_OPTIONS],
    queryFn: () => ingredientsApi.list(INGREDIENT_OPTIONS),
  });
  const save = useMutation({
    mutationFn: (values: PurchaseFormValues) => {
      const body = {
        supplierId: values.supplierId,
        notes: values.notes || undefined,
        items: values.items.map((item) => ({
          ingredientId: item.ingredientId,
          quantity: { amount: parseDecimal(item.amount), unit: item.unit },
          totalCents: parseMoneyToCents(item.total),
        })),
      };
      return purchase
        ? purchasesApi.update(purchase.id, body)
        : purchasesApi.create({ ...body, unitId: values.unitId });
    },
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: [PURCHASES_KEY] }),
        queryClient.invalidateQueries({ queryKey: [STOCK_KEY] }),
        queryClient.invalidateQueries({ queryKey: [MOVEMENTS_KEY] }),
        // a compra pendente entra na conta da previsão
        queryClient.invalidateQueries({ queryKey: [FORECAST_KEY] }),
      ]),
  });
  const form = useForm<PurchaseFormValues>({
    resolver: zodResolver(purchaseSchema),
    defaultValues: {
      unitId: "",
      supplierId: "",
      notes: "",
      items: [emptyItem()],
    },
  });
  const items = useFieldArray({ control: form.control, name: "items" });

  useEffect(() => {
    if (!open) {
      return;
    }
    form.reset({
      unitId: purchase?.unit.id ?? draft?.unitId ?? defaultUnitId,
      supplierId: purchase?.supplier.id ?? draft?.supplierId ?? "",
      notes: purchase?.notes ?? "",
      items: purchase
        ? purchase.items.map((item) => ({
            ingredientId: item.ingredient.id,
            amount: numberToText(item.quantity),
            unit: item.measureUnit,
            total: centsToText(item.totalCents),
          }))
        : (draft?.items ?? [emptyItem()]),
    });
  }, [open, purchase, draft, defaultUnitId, form]);

  const ingredientList = ingredients.data?.content ?? [];
  const ingredientOptions = withCurrent(
    [
      ...ingredientList,
      ...(draft?.ingredients ?? []).filter(
        (item) => !ingredientList.some((option) => option.id === item.id),
      ),
    ],
    purchase?.items.map((item) => item.ingredient) ?? [],
  );
  const supplierOptions = withCurrent(
    suppliers.data?.content ?? [],
    purchase ? [purchase.supplier] : [],
  );

  /** Medida do ingrediente da linha: das opções ativas, ou do item já salvo. */
  function measureOf(ingredientId: string) {
    return (
      ingredientList.find((ingredient) => ingredient.id === ingredientId)
        ?.measureUnit ??
      purchase?.items.find((item) => item.ingredient.id === ingredientId)
        ?.measureUnit ??
      draft?.items.find((item) => item.ingredientId === ingredientId)?.unit ??
      "KG"
    );
  }

  const watchedItems = form.watch("items");
  const totalCents = watchedItems.reduce((sum, item) => {
    const cents = parseMoneyToCents(item.total);
    return Number.isNaN(cents) ? sum : sum + cents;
  }, 0);

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success(purchase ? "Compra atualizada" : "Compra criada");
        onOpenChange(false);
      },
      onError: (error) =>
        showApiError(form, error, {
          INVALID_SUPPLIER: "supplierId",
          UNIT_INACTIVE: "unitId",
          UNIT_NOT_FOUND: "unitId",
        }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={purchase ? "Editar compra" : "Nova compra"}
      description="Lance os itens como estão na nota. O estoque só muda quando a compra for recebida."
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField
            control={form.control}
            name="unitId"
            render={({ field }) => (
              <FormItem>
                <FormLabel>Unidade</FormLabel>
                <FormControl>
                  <NativeSelect {...field} disabled={purchase !== undefined}>
                    <option value="">Escolha...</option>
                    {units.map((unit) => (
                      <option key={unit.id} value={unit.id}>
                        {unit.name}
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
            name="supplierId"
            render={({ field }) => (
              <FormItem>
                <FormLabel>Fornecedor</FormLabel>
                <FormControl>
                  <NativeSelect {...field}>
                    <option value="">Escolha...</option>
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
        </div>

        <fieldset className="space-y-3">
          <legend className="text-sm font-medium">Itens</legend>
          {items.fields.map((row, index) => (
            <div
              key={row.id}
              className="grid gap-2 rounded-md border p-3 sm:grid-cols-[1fr_auto]"
            >
              <div className="space-y-2">
                <FormField
                  control={form.control}
                  name={`items.${index}.ingredientId`}
                  render={({ field }) => (
                    <FormItem>
                      <FormLabel>Ingrediente</FormLabel>
                      <FormControl>
                        <NativeSelect
                          {...field}
                          onChange={(event) => {
                            field.onChange(event);
                            form.setValue(
                              `items.${index}.unit`,
                              measureOf(event.target.value),
                            );
                          }}
                        >
                          <option value="">Escolha...</option>
                          {ingredientOptions.map((ingredient) => (
                            <option key={ingredient.id} value={ingredient.id}>
                              {ingredient.name}
                            </option>
                          ))}
                        </NativeSelect>
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />
                <div className="grid gap-2 sm:grid-cols-[2fr_1fr]">
                  <QuantityFields
                    form={form}
                    amountName={`items.${index}.amount`}
                    unitName={`items.${index}.unit`}
                    label="Quantidade"
                    measureUnit={measureOf(
                      watchedItems[index]?.ingredientId ?? "",
                    )}
                  />
                  <FormField
                    control={form.control}
                    name={`items.${index}.total`}
                    render={({ field }) => (
                      <FormItem>
                        <FormLabel>Valor total (R$)</FormLabel>
                        <FormControl>
                          <Input
                            inputMode="decimal"
                            autoComplete="off"
                            {...field}
                          />
                        </FormControl>
                        <FormMessage />
                      </FormItem>
                    )}
                  />
                </div>
              </div>
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={`Remover item ${index + 1}`}
                disabled={items.fields.length === 1}
                onClick={() => items.remove(index)}
              >
                <X />
              </Button>
            </div>
          ))}
          <div className="flex items-center justify-between">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => items.append(emptyItem())}
            >
              <Plus /> Adicionar item
            </Button>
            <span className="text-sm">
              Total: <strong>{formatMoney(totalCents)}</strong>
            </span>
          </div>
          {form.formState.errors.items?.root?.message && (
            <p className="text-sm text-destructive">
              {form.formState.errors.items.root.message}
            </p>
          )}
        </fieldset>

        <TextField
          control={form.control}
          name="notes"
          label="Observação (opcional)"
          multiline
        />
      </Form>
    </FormDialog>
  );
}
