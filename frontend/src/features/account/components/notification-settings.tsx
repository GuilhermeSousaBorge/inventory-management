"use client";

// Liga e desliga o resumo diário do estoque por e-mail. Só aparece para quem o recebe:
// admin e gerente. Salva ao clicar, sem botão, e a resposta da API atualiza o "me" em
// cache, então o estado mostrado é sempre o que está gravado.

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { meQueryKey, useMe } from "@/features/auth/hooks";
import { can } from "@/features/auth/permissions";
import { notificationsApi } from "@/features/users/api";

export function NotificationSettings() {
  const queryClient = useQueryClient();
  const { data: me } = useMe();
  const change = useMutation({
    mutationFn: notificationsApi.changeOwn,
    onSuccess: (user) => {
      queryClient.setQueryData(meQueryKey, user);
      toast.success(
        user.stockSummaryEnabled ? "Resumo ligado" : "Resumo desligado",
      );
    },
    onError: (error) => toast.error(error.message),
  });

  if (!me || !can.receiveStockSummary(me.role)) {
    return null;
  }

  return (
    <section aria-labelledby="notifications" className="space-y-2">
      <h2 id="notifications" className="text-lg font-semibold">
        Avisos
      </h2>
      <label className="flex items-start gap-2 text-sm">
        <input
          type="checkbox"
          className="mt-0.5 size-4 accent-primary"
          checked={me.stockSummaryEnabled}
          disabled={change.isPending}
          onChange={(event) =>
            change.mutate({ stockSummaryEnabled: event.target.checked })
          }
        />
        <span>
          Receber o resumo do estoque por e-mail
          <span className="block text-muted-foreground">
            Uma vez por dia, de manhã, só quando houver item negativo ou abaixo
            do mínimo. Vai para {me.email}.
          </span>
        </span>
      </label>
    </section>
  );
}
