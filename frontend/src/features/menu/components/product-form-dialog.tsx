"use client";

// Criar ou editar um produto do cardápio, com as variações e a ficha técnica de cada uma.
//
// São duas listas dinâmicas, uma dentro da outra (useFieldArray do react-hook-form):
// a lista de variações aqui, e a ficha técnica de cada variação no VariantFields. Cada
// lista precisa do seu próprio useFieldArray, por isso a variação é um componente.
//
// Tirar uma variação da lista não a apaga: o backend a desativa, porque pedidos antigos
// apontam para ela. Pôr de volta o mesmo nome reaproveita a mesma variação.

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, X } from "lucide-react";
import { useEffect } from "react";
import { type UseFormReturn, useFieldArray, useForm } from "react-hook-form";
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
import {
  INGREDIENTS_KEY,
  type Ingredient,
  ingredientsApi,
  type MeasureUnitCode,
} from "@/features/ingredients/api";
import { QuantityFields } from "@/features/stock/components/quantity-fields";
import { parseDecimal, parseMoneyToCents } from "@/lib/format";
import { PRODUCTS_KEY, type Product, productsApi } from "../api";
import {
  type ProductFormValues,
  productSchema,
  type RecipeLineValues,
} from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  product?: Product;
};

type IngredientOption = {
  id: string;
  name: string;
  measureUnit: MeasureUnitCode;
};

const INGREDIENT_OPTIONS = { active: true, size: 100 };

function emptyLine(): RecipeLineValues {
  return { ingredientId: "", amount: "", unit: "G" };
}

function emptyVariant(): ProductFormValues["variants"][number] {
  return { name: "", price: "", recipe: [emptyLine()] };
}

/** 5490 centavos viram "54,90" para o campo de preço. */
function centsToText(cents: number) {
  return (cents / 100).toFixed(2).replace(".", ",");
}

/**
 * Opções de ingrediente: os ativos, mais os que já estão na ficha e foram desativados
 * depois (o backend deixa manter; só não deixa colocar um desativado novo).
 */
function ingredientOptions(active: Ingredient[], product?: Product) {
  const options: IngredientOption[] = active.map((ingredient) => ({
    id: ingredient.id,
    name: ingredient.name,
    measureUnit: ingredient.measureUnit,
  }));
  for (const line of product?.variants.flatMap((v) => v.recipe) ?? []) {
    if (!options.some((option) => option.id === line.ingredient.id)) {
      options.push({
        id: line.ingredient.id,
        name: `${line.ingredient.name} (inativo)`,
        measureUnit: line.measureUnit,
      });
    }
  }
  return options;
}

export function ProductFormDialog({ open, onOpenChange, product }: Props) {
  const queryClient = useQueryClient();
  const ingredients = useQuery({
    queryKey: [INGREDIENTS_KEY, INGREDIENT_OPTIONS],
    queryFn: () => ingredientsApi.list(INGREDIENT_OPTIONS),
  });
  const save = useMutation({
    mutationFn: (values: ProductFormValues) => {
      const body = {
        name: values.name,
        description: values.description || undefined,
        variants: values.variants.map((variant) => ({
          name: variant.name,
          priceCents: parseMoneyToCents(variant.price),
          recipe: variant.recipe.map((line) => ({
            ingredientId: line.ingredientId,
            quantity: { amount: parseDecimal(line.amount), unit: line.unit },
          })),
        })),
      };
      return product
        ? productsApi.update(product.id, body)
        : productsApi.create(body);
    },
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: [PRODUCTS_KEY] }),
  });
  const form = useForm<ProductFormValues>({
    resolver: zodResolver(productSchema),
    defaultValues: { name: "", description: "", variants: [emptyVariant()] },
  });
  const variants = useFieldArray({ control: form.control, name: "variants" });

  useEffect(() => {
    if (!open) {
      return;
    }
    form.reset({
      name: product?.name ?? "",
      description: product?.description ?? "",
      variants: product
        ? product.variants.map((variant) => ({
            name: variant.name,
            price: centsToText(variant.priceCents),
            recipe: variant.recipe.map((line) => ({
              ingredientId: line.ingredient.id,
              amount: String(line.quantity).replace(".", ","),
              unit: line.measureUnit,
            })),
          }))
        : [emptyVariant()],
    });
  }, [open, product, form]);

  const options = ingredientOptions(ingredients.data?.content ?? [], product);

  const onSubmit = form.handleSubmit((values) =>
    save.mutate(values, {
      onSuccess: () => {
        toast.success(product ? "Produto atualizado" : "Produto criado");
        onOpenChange(false);
      },
      onError: (error) =>
        showApiError(form, error, { PRODUCT_NAME_TAKEN: "name" }),
    }),
  );

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={product ? "Editar produto" : "Novo produto"}
      description="Cada variação tem o seu preço e a sua ficha técnica, que é o que sai do estoque quando o pedido vai para o preparo."
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField control={form.control} name="name" label="Nome" />
        <TextField
          control={form.control}
          name="description"
          label="Descrição (opcional)"
        />

        <fieldset className="space-y-3">
          <legend className="text-sm font-medium">Variações</legend>
          {variants.fields.map((row, index) => (
            <VariantFields
              key={row.id}
              form={form}
              index={index}
              options={options}
              canRemove={variants.fields.length > 1}
              onRemove={() => variants.remove(index)}
            />
          ))}
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => variants.append(emptyVariant())}
          >
            <Plus /> Adicionar variação
          </Button>
        </fieldset>
      </Form>
    </FormDialog>
  );
}

type VariantProps = {
  form: UseFormReturn<ProductFormValues>;
  index: number;
  options: IngredientOption[];
  canRemove: boolean;
  onRemove: () => void;
};

/** Uma variação: nome, preço e a ficha técnica (a segunda lista dinâmica). */
function VariantFields({
  form,
  index,
  options,
  canRemove,
  onRemove,
}: VariantProps) {
  const recipe = useFieldArray({
    control: form.control,
    name: `variants.${index}.recipe`,
  });
  const lines = form.watch(`variants.${index}.recipe`);

  function measureOf(ingredientId: string): MeasureUnitCode {
    return (
      options.find((option) => option.id === ingredientId)?.measureUnit ?? "G"
    );
  }

  const recipeError =
    form.formState.errors.variants?.[index]?.recipe?.root?.message ??
    form.formState.errors.variants?.[index]?.recipe?.message;

  return (
    <div className="space-y-3 rounded-md border p-3">
      <div className="grid grid-cols-[1fr_8rem_auto] items-start gap-2">
        <TextField
          control={form.control}
          name={`variants.${index}.name`}
          label="Variação"
          placeholder="P, M, G ou Única"
        />
        <FormField
          control={form.control}
          name={`variants.${index}.price`}
          render={({ field }) => (
            <FormItem>
              <FormLabel>Preço (R$)</FormLabel>
              <FormControl>
                <Input inputMode="decimal" autoComplete="off" {...field} />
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
          aria-label={`Remover variação ${index + 1}`}
          disabled={!canRemove}
          onClick={onRemove}
        >
          <X />
        </Button>
      </div>

      <p className="text-sm text-muted-foreground">Ficha técnica</p>
      {recipe.fields.map((row, lineIndex) => (
        <div
          key={row.id}
          className="grid grid-cols-[1fr_auto] items-start gap-2"
        >
          <div className="grid gap-2 sm:grid-cols-2">
            <FormField
              control={form.control}
              name={`variants.${index}.recipe.${lineIndex}.ingredientId`}
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Ingrediente</FormLabel>
                  <FormControl>
                    <NativeSelect
                      {...field}
                      onChange={(event) => {
                        field.onChange(event);
                        form.setValue(
                          `variants.${index}.recipe.${lineIndex}.unit`,
                          measureOf(event.target.value),
                        );
                      }}
                    >
                      <option value="">Escolha...</option>
                      {options.map((option) => (
                        <option key={option.id} value={option.id}>
                          {option.name}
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
              amountName={`variants.${index}.recipe.${lineIndex}.amount`}
              unitName={`variants.${index}.recipe.${lineIndex}.unit`}
              label="Quantidade"
              measureUnit={measureOf(lines?.[lineIndex]?.ingredientId ?? "")}
            />
          </div>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            className="mt-6"
            aria-label={`Remover ingrediente ${lineIndex + 1} da variação ${index + 1}`}
            disabled={recipe.fields.length === 1}
            onClick={() => recipe.remove(lineIndex)}
          >
            <X />
          </Button>
        </div>
      ))}
      <Button
        type="button"
        variant="ghost"
        size="sm"
        onClick={() => recipe.append(emptyLine())}
      >
        <Plus /> Adicionar ingrediente
      </Button>
      {recipeError && <p className="text-sm text-destructive">{recipeError}</p>}
    </div>
  );
}
