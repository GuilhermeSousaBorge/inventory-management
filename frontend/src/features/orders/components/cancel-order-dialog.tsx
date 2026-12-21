"use client";

// Cancelamento de pedido.
//
// Antes do preparo nada saiu do estoque: basta confirmar (o motivo é opcional).
// Durante o preparo o estoque já baixou, então a pessoa diz o motivo e o que aconteceu
// com os ingredientes (ADR 013):
// - "Voltaram ao estoque" (padrão): grava um estorno (ORDER_REVERSAL) por ingrediente.
// - "Foram descartados": a pizza já estava montada ou no forno. O saldo não volta e
//   a baixa passa a contar como desperdício nos relatórios.

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { TextField } from "@/components/resource/text-field";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
} from "@/components/ui/form";
import { shortId } from "@/lib/format";
import { canceledStockLabels, type Order, ordersApi } from "../api";
import { useOrderMutation } from "../hooks";
import { type CancelFormValues, cancelSchema } from "../schemas";

type Props = {
  order: Order | null;
  onOpenChange: (open: boolean) => void;
};

const STOCK_OPTIONS = [
  {
    value: "RETURN",
    label: "Os ingredientes voltam ao estoque",
    hint: "Nada foi usado de verdade.",
  },
  {
    value: "DISCARD",
    label: "Os ingredientes foram descartados",
    hint: "A pizza já estava montada ou no forno; conta como desperdício.",
  },
] as const;

export function CancelOrderDialog({ order, onOpenChange }: Props) {
  const cancel = useOrderMutation((values: CancelFormValues) =>
    ordersApi.cancel(order?.id ?? "", {
      reason: values.reason || undefined,
      stock: values.inPreparation ? values.stock : undefined,
    }),
  );
  const form = useForm<CancelFormValues>({
    resolver: zodResolver(cancelSchema),
    defaultValues: { inPreparation: false, reason: "", stock: "RETURN" },
  });
  const inPreparation = order?.status === "IN_PREPARATION";

  useEffect(() => {
    if (order) {
      form.reset({ inPreparation, reason: "", stock: "RETURN" });
    }
  }, [order, inPreparation, form]);

  const onSubmit = form.handleSubmit((values) =>
    cancel.mutate(values, {
      onSuccess: (canceled) => {
        toast.success(
          canceled.canceledStock
            ? `Pedido cancelado. ${canceledStockLabels[canceled.canceledStock]}.`
            : "Pedido cancelado",
        );
        onOpenChange(false);
      },
      onError: (error) =>
        showApiError(form, error, { INVALID_REASON: "reason" }),
    }),
  );

  return (
    <FormDialog
      open={order !== null}
      onOpenChange={onOpenChange}
      title={`Cancelar pedido ${order ? shortId(order.id) : ""}?`}
      description={
        inPreparation
          ? "O pedido já está em preparo e o estoque já baixou. Diga o que aconteceu com os ingredientes."
          : "O pedido ainda não foi para o preparo: o estoque não muda."
      }
      isPending={cancel.isPending}
      onSubmit={onSubmit}
      submitLabel="Cancelar pedido"
      closeLabel="Voltar"
    >
      <Form {...form}>
        <TextField
          control={form.control}
          name="reason"
          label={inPreparation ? "Motivo" : "Motivo (opcional)"}
          placeholder="Cliente desistiu, pizza queimou..."
        />
        {inPreparation && (
          <FormField
            control={form.control}
            name="stock"
            render={({ field }) => (
              <FormItem>
                <FormLabel>Ingredientes</FormLabel>
                <FormControl>
                  <div role="radiogroup" className="space-y-2">
                    {STOCK_OPTIONS.map((option) => (
                      <label
                        key={option.value}
                        className="flex items-start gap-2 rounded-md border p-3 text-sm"
                      >
                        <input
                          type="radio"
                          name={field.name}
                          value={option.value}
                          checked={field.value === option.value}
                          onChange={() => field.onChange(option.value)}
                          className="mt-1"
                        />
                        <span>
                          <span className="font-medium">{option.label}</span>
                          <span className="block text-muted-foreground">
                            {option.hint}
                          </span>
                        </span>
                      </label>
                    ))}
                  </div>
                </FormControl>
              </FormItem>
            )}
          />
        )}
      </Form>
    </FormDialog>
  );
}
