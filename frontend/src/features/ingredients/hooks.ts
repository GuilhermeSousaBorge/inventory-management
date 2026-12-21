"use client";

// Dados de apoio do formulário de ingrediente: medidas, categorias e fornecedores ativos.

import { useQuery } from "@tanstack/react-query";
import { CATEGORIES_KEY, categoriesApi } from "@/features/categories/api";
import { SUPPLIERS_KEY, suppliersApi } from "@/features/suppliers/api";
import { measureUnitsApi } from "./api";

/** A tabela de conversão nunca muda enquanto o app roda: busca uma vez só. */
export function useMeasureUnits() {
  return useQuery({
    queryKey: ["measure-units"],
    queryFn: measureUnitsApi.list,
    staleTime: Number.POSITIVE_INFINITY,
  });
}

/**
 * Opções dos seletores: só itens ativos, até 100 (o máximo de uma página). Uma
 * pizzaria tem dezenas de categorias e fornecedores; se um dia passar de 100, o
 * seletor vira uma busca.
 */
const OPTIONS = { active: true, size: 100 };

export function useCategoryOptions() {
  return useQuery({
    queryKey: [CATEGORIES_KEY, OPTIONS],
    queryFn: () => categoriesApi.list(OPTIONS),
  });
}

export function useSupplierOptions() {
  return useQuery({
    queryKey: [SUPPLIERS_KEY, OPTIONS],
    queryFn: () => suppliersApi.list(OPTIONS),
  });
}
