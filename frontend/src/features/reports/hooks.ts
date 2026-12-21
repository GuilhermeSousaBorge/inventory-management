"use client";

// Hook dos relatórios. Só o relatório da aba aberta é buscado (enabled), e trocar de
// filtro mantém o anterior na tela enquanto o novo chega (keepPreviousData).

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { REPORTS_KEY, type ReportFilters } from "./api";

export function useReport<T>(
  name: string,
  fetcher: (filters: ReportFilters) => Promise<T>,
  filters: ReportFilters,
  enabled: boolean,
) {
  return useQuery({
    queryKey: [REPORTS_KEY, name, filters],
    queryFn: () => fetcher(filters),
    enabled: enabled && filters.from !== "" && filters.to !== "",
    placeholderData: keepPreviousData,
  });
}
