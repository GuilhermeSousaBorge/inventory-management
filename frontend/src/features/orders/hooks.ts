"use client";

// Hooks de pedidos. Toda mudança de pedido pode mexer no estoque (preparar dá baixa,
// cancelar em preparo estorna), então invalida também as telas de estoque e histórico.

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PRODUCTS_KEY, productsApi, variantLabel } from "@/features/menu/api";
import { MOVEMENTS_KEY, STOCK_KEY } from "@/features/stock/api";
import { ORDERS_KEY } from "./api";

export function useOrderMutation<TInput, TResult>(
  mutationFn: (input: TInput) => Promise<TResult>,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: [ORDERS_KEY] }),
        queryClient.invalidateQueries({ queryKey: [STOCK_KEY] }),
        queryClient.invalidateQueries({ queryKey: [MOVEMENTS_KEY] }),
      ]),
  });
}

export type MenuOption = { id: string; label: string; priceCents: number };

const MENU_OPTIONS = { active: true, size: 100 };

/**
 * O cardápio ativo como uma lista plana de itens vendáveis ("Margherita G"), para o
 * seletor do pedido. Até 100 produtos (o máximo de uma página); um cardápio maior pede
 * uma busca no lugar do seletor.
 */
export function useMenuOptions() {
  return useQuery({
    queryKey: [PRODUCTS_KEY, MENU_OPTIONS],
    queryFn: () => productsApi.list(MENU_OPTIONS),
    select: (page): MenuOption[] =>
      page.content.flatMap((product) =>
        product.variants.map((variant) => ({
          id: variant.id,
          label: variantLabel(product.name, variant.name),
          priceCents: variant.priceCents,
        })),
      ),
  });
}
