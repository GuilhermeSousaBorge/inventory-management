"use client";

// Hooks do estoque. Toda operação que muda saldo invalida as duas telas (estoque e
// histórico), porque um movimento novo muda as duas.

import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import type { QueryParams } from "@/lib/api/resource";
import { MOVEMENTS_KEY, movementsApi, STOCK_KEY, stockApi } from "./api";

export function useStock(unitId: string, params: QueryParams) {
  return useQuery({
    queryKey: [STOCK_KEY, unitId, params],
    queryFn: () => stockApi.list(unitId, params),
    enabled: unitId !== "",
    placeholderData: keepPreviousData,
  });
}

export function useMovements(unitId: string, params: QueryParams) {
  return useQuery({
    queryKey: [MOVEMENTS_KEY, unitId, params],
    queryFn: () => movementsApi.list(unitId, params),
    enabled: unitId !== "",
    placeholderData: keepPreviousData,
  });
}

/** Envolve qualquer chamada que mexe no estoque e atualiza as telas depois. */
export function useStockMutation<TInput, TResult>(
  mutationFn: (input: TInput) => Promise<TResult>,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: [STOCK_KEY] }),
        queryClient.invalidateQueries({ queryKey: [MOVEMENTS_KEY] }),
      ]),
  });
}
