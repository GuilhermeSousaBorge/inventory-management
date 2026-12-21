"use client";

// Hooks dos alertas de estoque.
//
// Os alertas dependem do saldo, que muda a cada movimento. Em vez de cada mutação do
// estoque, das compras e dos pedidos lembrar de invalidar os alertas, a consulta fica
// "velha" logo (staleTime 0, o padrão) e é refeita a cada troca de tela e a cada
// minuto (refetchInterval): simples e bom o bastante para um painel.

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import type { QueryParams } from "@/lib/api/resource";
import { ALERTS_KEY, alertsApi } from "./api";

const ONE_MINUTE = 60_000;

export function useStockAlerts(params: QueryParams) {
  return useQuery({
    queryKey: [ALERTS_KEY, "list", params],
    queryFn: () => alertsApi.list(params),
    placeholderData: keepPreviousData,
    refetchInterval: ONE_MINUTE,
  });
}

export function useStockAlertSummary() {
  return useQuery({
    queryKey: [ALERTS_KEY, "summary"],
    queryFn: alertsApi.summary,
    refetchInterval: ONE_MINUTE,
  });
}
