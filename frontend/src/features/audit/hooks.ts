"use client";

// Hook da auditoria: lista paginada, com o filtro na chave do cache.

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import type { QueryParams } from "@/lib/api/resource";
import { AUDIT_KEY, auditApi } from "./api";

export function useAudit(params: QueryParams) {
  return useQuery({
    queryKey: [AUDIT_KEY, params],
    queryFn: () => auditApi.list(params),
    enabled: params.from !== "" && params.to !== "",
    placeholderData: keepPreviousData,
  });
}
