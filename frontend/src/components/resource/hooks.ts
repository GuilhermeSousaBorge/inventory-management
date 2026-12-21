"use client";

// Hooks do TanStack Query compartilhados pelas telas de cadastro.
//
// A chave do cache é [recurso, parâmetros]: mudar a busca ou a página vira outra
// entrada no cache. Depois de salvar ou desativar, invalidateQueries([recurso])
// marca todas as listas daquele recurso como velhas, e a tela busca de novo.

import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import type { QueryParams, ResourceApi } from "@/lib/api/resource";

export function useResourceList<TResponse, TRequest, TPage>(
  key: string,
  resource: ResourceApi<TResponse, TRequest, TPage>,
  params: QueryParams,
) {
  return useQuery({
    queryKey: [key, params],
    queryFn: () => resource.list(params),
    // mantém a página anterior na tela enquanto a próxima carrega (sem "piscar")
    placeholderData: keepPreviousData,
  });
}

export function useSaveResource<TResponse, TRequest, TPage>(
  key: string,
  resource: ResourceApi<TResponse, TRequest, TPage>,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, input }: { id?: string; input: TRequest }) =>
      id ? resource.update(id, input) : resource.create(input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [key] }),
  });
}

export function useToggleActive<TResponse, TRequest, TPage>(
  key: string,
  resource: ResourceApi<TResponse, TRequest, TPage>,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, active }: { id: string; active: boolean }) =>
      active ? resource.deactivate(id) : resource.activate(id),
    onSuccess: (_, { active }) => {
      toast.success(active ? "Desativado" : "Reativado");
      return queryClient.invalidateQueries({ queryKey: [key] });
    },
    onError: (error) => toast.error(error.message),
  });
}

/**
 * Estado de uma tela de lista: texto da busca, "mostrar inativos" e página.
 * A busca espera 300 ms sem digitação antes de ir à API (debounce), para não
 * disparar uma requisição por tecla.
 */
export function useListState() {
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [showInactive, setShowInactive] = useState(false);
  const [page, setPage] = useState(0);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(search);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  return {
    search,
    setSearch,
    showInactive,
    setShowInactive: (value: boolean) => {
      setShowInactive(value);
      setPage(0);
    },
    page,
    setPage,
    /** Parâmetros prontos para a API. Sem "mostrar inativos", pede só os ativos. */
    params: {
      search: debouncedSearch,
      active: showInactive ? undefined : true,
      page,
    } satisfies QueryParams,
  };
}
