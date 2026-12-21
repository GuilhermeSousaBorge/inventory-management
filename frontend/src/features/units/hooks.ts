"use client";

// Escolha da unidade nas telas de estoque, movimentações e compras.
//
// A lista vem de GET /api/units, que já filtra pelo vínculo: o gerente só recebe as
// unidades dele, o admin recebe todas. A unidade escolhida fica no sessionStorage
// para não voltar à primeira a cada troca de tela.

import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { transferDestinationsApi, UNITS_KEY, unitsApi } from "./api";

const STORAGE_KEY = "easy-inventory:unit";
const OPTIONS = { active: true, size: 100 };

export function useUnitOptions() {
  return useQuery({
    queryKey: [UNITS_KEY, OPTIONS],
    queryFn: () => unitsApi.list(OPTIONS),
  });
}

/** Só é buscado quando o formulário de transferência abre (enabled). */
export function useTransferDestinations(enabled: boolean) {
  return useQuery({
    queryKey: [UNITS_KEY, "transfer-destinations"],
    queryFn: transferDestinationsApi.list,
    enabled,
  });
}

/** Unidade selecionada: a última usada, se ainda estiver na lista; senão a primeira. */
export function useSelectedUnit() {
  const units = useUnitOptions();
  const [selected, setSelected] = useState("");

  useEffect(() => {
    const options = units.data?.content ?? [];
    if (options.length === 0 || options.some((unit) => unit.id === selected)) {
      return;
    }
    const saved = sessionStorage.getItem(STORAGE_KEY);
    const initial = options.find((unit) => unit.id === saved) ?? options[0];
    setSelected(initial.id);
  }, [units.data, selected]);

  return {
    units: units.data?.content ?? [],
    isLoading: units.isLoading,
    unitId: selected,
    setUnitId: (id: string) => {
      sessionStorage.setItem(STORAGE_KEY, id);
      setSelected(id);
    },
  };
}
