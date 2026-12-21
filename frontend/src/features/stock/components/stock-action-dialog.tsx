"use client";

// Os quatro formulários que mexem no estoque de um ingrediente, abertos a partir de
// uma linha da tela de estoque: estoque mínimo, perda, ajuste e transferência.
//
// Ficam num arquivo só porque compartilham tudo (ingrediente, unidade, quantidade
// com medida, tratamento de erro) e mudam só os campos do meio.

import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect } from "react";
import { type DefaultValues, type FieldValues, useForm } from "react-hook-form";
import { toast } from "sonner";
import type { ZodType } from "zod";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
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
import { useTransferDestinations } from "@/features/units/hooks";
import { formatQuantity, parseDecimal } from "@/lib/format";
import { movementsApi, type StockItem, stockApi } from "../api";
import { useStockMutation } from "../hooks";
import {
  type AdjustmentFormValues,
  adjustmentSchema,
  type LossFormValues,
  lossSchema,
  type MinimumFormValues,
  minimumSchema,
  type TransferFormValues,
  transferSchema,
} from "../schemas";
import { QuantityFields } from "./quantity-fields";

export type StockAction = "minimum" | "loss" | "adjustment" | "transfer";

type Props = {
  action: StockAction | null;
  onClose: () => void;
  unitId: string;
  item: StockItem | undefined;
  symbol: string;
};

export function StockActionDialog(props: Props) {
  if (!props.item) {
    return null;
  }
  const common = { ...props, item: props.item };
  return (
    <>
      <MinimumForm {...common} open={props.action === "minimum"} />
      <LossForm {...common} open={props.action === "loss"} />
      <AdjustmentForm {...common} open={props.action === "adjustment"} />
      <TransferForm {...common} open={props.action === "transfer"} />
    </>
  );
}

type FormProps = Omit<Props, "item" | "action"> & {
  item: StockItem;
  open: boolean;
};

/** Monta o react-hook-form e reinicia os campos a cada abertura. */
function useActionForm<T extends FieldValues>(
  schema: ZodType<T, T>,
  open: boolean,
  defaults: DefaultValues<T>,
) {
  const form = useForm<T>({
    resolver: zodResolver(schema),
    defaultValues: defaults,
  });
  // biome-ignore lint/correctness/useExhaustiveDependencies: reinicia só ao abrir
  useEffect(() => {
    if (open) {
      form.reset(defaults);
    }
  }, [open, form]);
  return form;
}

function description(item: StockItem, symbol: string) {
  return `${item.ingredient.name}: saldo atual ${formatQuantity(item.quantity, symbol)}`;
}

function MinimumForm({ open, onClose, unitId, item, symbol }: FormProps) {
  const form = useActionForm<MinimumFormValues>(minimumSchema, open, {
    amount:
      item.minimumQuantity === null
        ? ""
        : String(item.minimumQuantity).replace(".", ","),
    unit: item.measureUnit,
  });
  const save = useStockMutation((values: MinimumFormValues) =>
    stockApi.defineMinimum(unitId, item.ingredient.id, {
      minimum:
        values.amount.trim() === ""
          ? null
          : { amount: parseDecimal(values.amount), unit: values.unit },
    }),
  );

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success("Estoque mínimo salvo");
        onClose();
      },
      onError: (error) =>
        showApiError(form, error, { INCOMPATIBLE_UNITS: "unit" }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={(value) => !value && onClose()}
      title="Estoque mínimo"
      description={`${description(item, symbol)}. Deixe vazio para não ter mínimo nesta unidade.`}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <QuantityFields
          form={form}
          amountName="amount"
          unitName="unit"
          label="Mínimo"
          measureUnit={item.measureUnit}
        />
      </Form>
    </FormDialog>
  );
}

function LossForm({ open, onClose, unitId, item, symbol }: FormProps) {
  const form = useActionForm<LossFormValues>(lossSchema, open, {
    type: "WASTE",
    amount: "",
    unit: item.measureUnit,
    reason: "",
  });
  const save = useStockMutation((values: LossFormValues) =>
    movementsApi.loss(unitId, {
      ingredientId: item.ingredient.id,
      type: values.type,
      quantity: { amount: parseDecimal(values.amount), unit: values.unit },
      reason: values.reason || undefined,
    }),
  );

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success("Perda registrada");
        onClose();
      },
      onError: (error) =>
        showApiError(form, error, {
          INSUFFICIENT_STOCK: "amount",
          INVALID_QUANTITY: "amount",
          INCOMPATIBLE_UNITS: "unit",
        }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={(value) => !value && onClose()}
      title="Registrar perda"
      description={description(item, symbol)}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <FormField
          control={form.control}
          name="type"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Tipo</FormLabel>
              <FormControl>
                <NativeSelect {...field}>
                  <option value="WASTE">Desperdício no preparo</option>
                  <option value="SPOILAGE">Descarte por validade</option>
                </NativeSelect>
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        <QuantityFields
          form={form}
          amountName="amount"
          unitName="unit"
          label="Quantidade perdida"
          measureUnit={item.measureUnit}
        />
        <TextField
          control={form.control}
          name="reason"
          label="Motivo (opcional)"
        />
      </Form>
    </FormDialog>
  );
}

function AdjustmentForm({ open, onClose, unitId, item, symbol }: FormProps) {
  const form = useActionForm<AdjustmentFormValues>(adjustmentSchema, open, {
    amount: "",
    unit: item.measureUnit,
    reason: "",
  });
  const save = useStockMutation((values: AdjustmentFormValues) =>
    movementsApi.adjust(unitId, {
      ingredientId: item.ingredient.id,
      countedQuantity: {
        amount: parseDecimal(values.amount),
        unit: values.unit,
      },
      reason: values.reason,
    }),
  );

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success("Ajuste registrado");
        onClose();
      },
      onError: (error) =>
        showApiError(form, error, {
          NOTHING_TO_ADJUST: "amount",
          INCOMPATIBLE_UNITS: "unit",
        }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={(value) => !value && onClose()}
      title="Ajuste de inventário"
      description={`${description(item, symbol)}. Informe quanto há de fato; o sistema calcula a diferença.`}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <QuantityFields
          form={form}
          amountName="amount"
          unitName="unit"
          label="Quantidade contada"
          measureUnit={item.measureUnit}
        />
        <TextField control={form.control} name="reason" label="Motivo" />
      </Form>
    </FormDialog>
  );
}

function TransferForm({ open, onClose, unitId, item, symbol }: FormProps) {
  const destinations = (
    useTransferDestinations(open).data?.content ?? []
  ).filter((unit) => unit.id !== unitId);
  const form = useActionForm<TransferFormValues>(transferSchema, open, {
    destinationUnitId: "",
    amount: "",
    unit: item.measureUnit,
    reason: "",
  });
  const save = useStockMutation((values: TransferFormValues) =>
    movementsApi.transfer(unitId, {
      ingredientId: item.ingredient.id,
      destinationUnitId: values.destinationUnitId,
      quantity: { amount: parseDecimal(values.amount), unit: values.unit },
      reason: values.reason || undefined,
    }),
  );

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success("Transferência registrada");
        onClose();
      },
      onError: (error) =>
        showApiError(form, error, {
          INSUFFICIENT_STOCK: "amount",
          INVALID_QUANTITY: "amount",
          INCOMPATIBLE_UNITS: "unit",
          INVALID_UNIT: "destinationUnitId",
          SAME_UNIT_TRANSFER: "destinationUnitId",
        }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={(value) => !value && onClose()}
      title="Transferir para outra unidade"
      description={description(item, symbol)}
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <FormField
          control={form.control}
          name="destinationUnitId"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Destino</FormLabel>
              <FormControl>
                <NativeSelect {...field}>
                  <option value="">Escolha...</option>
                  {destinations.map((unit) => (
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
        <QuantityFields
          form={form}
          amountName="amount"
          unitName="unit"
          label="Quantidade"
          measureUnit={item.measureUnit}
        />
        <TextField
          control={form.control}
          name="reason"
          label="Motivo (opcional)"
        />
      </Form>
    </FormDialog>
  );
}
