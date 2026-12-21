"use client";

// Criar ou editar um pedido recebido (PENDING): unidade, itens do cardápio e observação.
//
// O preço não é digitado: vem do cardápio. O total mostrado aqui é uma prévia; quem
// calcula de verdade é o backend, que guarda o preço do momento da venda em cada item.
// Ao editar, um item que já estava no pedido mantém o preço com que entrou, mesmo que o
// cardápio tenha mudado (e mesmo que tenha saído do cardápio).

import { zodResolver } from "@hookform/resolvers/zod";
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
import { variantLabel } from "@/features/menu/api";
import type { Unit } from "@/features/units/api";
import { formatMoney } from "@/lib/format";
import { type Order, ordersApi } from "../api";
import { type MenuOption, useMenuOptions, useOrderMutation } from "../hooks";
import { type OrderFormValues, orderSchema } from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  order?: Order;
  units: Unit[];
  defaultUnitId: string;
};

function emptyItem(): OrderFormValues["items"][number] {
  return { variantId: "", quantity: "1" };
}

/** Itens do cardápio, mais os do pedido que saíram do cardápio (com o preço antigo). */
function withCurrent(options: MenuOption[], order?: Order): MenuOption[] {
  const missing = (order?.items ?? [])
    .filter((item) => !options.some((option) => option.id === item.variantId))
    .map((item) => ({
      id: item.variantId,
      label: `${variantLabel(item.productName, item.variantName)} (fora do cardápio)`,
      priceCents: item.unitPriceCents,
    }));
  return [...options, ...missing];
}

export function OrderFormDialog({
  open,
  onOpenChange,
  order,
  units,
  defaultUnitId,
}: Props) {
  const menu = useMenuOptions();
  const save = useOrderMutation((values: OrderFormValues) => {
    const body = {
      notes: values.notes || undefined,
      items: values.items.map((item) => ({
        variantId: item.variantId,
        quantity: Number(item.quantity),
      })),
    };
    return order
      ? ordersApi.update(order.id, body)
      : ordersApi.create({ ...body, unitId: values.unitId });
  });
  const form = useForm<OrderFormValues>({
    resolver: zodResolver(orderSchema),
    defaultValues: { unitId: "", notes: "", items: [emptyItem()] },
  });
  const items = useFieldArray({ control: form.control, name: "items" });

  useEffect(() => {
    if (!open) {
      return;
    }
    form.reset({
      unitId: order?.unit.id ?? defaultUnitId,
      notes: order?.notes ?? "",
      items: order
        ? order.items.map((item) => ({
            variantId: item.variantId,
            quantity: String(item.quantity),
          }))
        : [emptyItem()],
    });
  }, [open, order, defaultUnitId, form]);

  const options = withCurrent(menu.data ?? [], order);

  /** Prévia: item que já estava no pedido usa o preço gravado; item novo, o do cardápio. */
  function priceOf(variantId: string) {
    const saved = order?.items.find((item) => item.variantId === variantId);
    return (
      saved?.unitPriceCents ??
      options.find((option) => option.id === variantId)?.priceCents ??
      0
    );
  }

  const watchedItems = form.watch("items");
  const totalCents = watchedItems.reduce((sum, item) => {
    const quantity = Number(item.quantity);
    return Number.isInteger(quantity)
      ? sum + priceOf(item.variantId) * quantity
      : sum;
  }, 0);

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success(order ? "Pedido atualizado" : "Pedido registrado");
        onOpenChange(false);
      },
      onError: (error) =>
        showApiError(form, error, {
          UNIT_INACTIVE: "unitId",
          UNIT_NOT_FOUND: "unitId",
        }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={order ? "Editar pedido" : "Novo pedido"}
      description="O estoque só baixa quando o pedido for para o preparo."
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <FormField
          control={form.control}
          name="unitId"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Unidade</FormLabel>
              <FormControl>
                <NativeSelect {...field} disabled={order !== undefined}>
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

        <fieldset className="space-y-3">
          <legend className="text-sm font-medium">Itens</legend>
          {items.fields.map((row, index) => (
            <div
              key={row.id}
              className="grid grid-cols-[1fr_6rem_auto] items-start gap-2"
            >
              <FormField
                control={form.control}
                name={`items.${index}.variantId`}
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Item</FormLabel>
                    <FormControl>
                      <NativeSelect {...field}>
                        <option value="">Escolha...</option>
                        {options.map((option) => (
                          <option key={option.id} value={option.id}>
                            {option.label} ({formatMoney(option.priceCents)})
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
                name={`items.${index}.quantity`}
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Qtd.</FormLabel>
                    <FormControl>
                      <Input
                        inputMode="numeric"
                        autoComplete="off"
                        {...field}
                      />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                className="mt-6"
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
        </fieldset>

        <TextField
          control={form.control}
          name="notes"
          label="Observação (opcional)"
          placeholder="Sem cebola, borda recheada..."
          multiline
        />
      </Form>
    </FormDialog>
  );
}
