"use client";

// Hook da previsão. Ela depende do saldo, dos pedidos e das compras; em vez de cada
// mutação lembrar de invalidá-la, a consulta nasce velha (staleTime 0) e é refeita toda
// vez que a tela abre. Criar a compra a partir daqui invalida na hora (PurchaseFormDialog).

import { useQuery } from "@tanstack/react-query";
import { FORECAST_KEY, forecastApi } from "./api";

export function useForecast(unitId: string, days: number) {
  return useQuery({
    queryKey: [FORECAST_KEY, unitId, days],
    queryFn: () => forecastApi.get(unitId, days),
    enabled: unitId !== "",
    staleTime: 0,
    // só segura o resultado anterior ao mudar os dias. Ao trocar de loja, mostrar os
    // números da outra enquanto carrega levaria a comprar para a loja errada
    placeholderData: (previous, query) =>
      query?.queryKey[1] === unitId ? previous : undefined,
  });
}
