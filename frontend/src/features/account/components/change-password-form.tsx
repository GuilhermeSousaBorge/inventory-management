"use client";

// Troca da própria senha. Pede a senha atual: quem pegou o computador com a sessão
// aberta não consegue trocar a senha e tomar a conta.

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { showApiError } from "@/components/resource/form-errors";
import { TextField } from "@/components/resource/text-field";
import { Button } from "@/components/ui/button";
import { Form } from "@/components/ui/form";
import { passwordApi } from "@/features/users/api";
import {
  type ChangePasswordValues,
  changePasswordSchema,
} from "@/features/users/schemas";

export function ChangePasswordForm() {
  const change = useMutation({ mutationFn: passwordApi.changeOwn });
  const form = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: "", newPassword: "", confirmation: "" },
  });

  const onSubmit = form.handleSubmit(({ currentPassword, newPassword }) =>
    change.mutate(
      { currentPassword, newPassword },
      {
        onSuccess: () => {
          toast.success("Senha alterada");
          form.reset();
        },
        onError: (error) =>
          showApiError(form, error, {
            WRONG_CURRENT_PASSWORD: "currentPassword",
          }),
      },
    ),
  );

  return (
    <Form {...form}>
      <form onSubmit={onSubmit} className="max-w-sm space-y-4" noValidate>
        <TextField
          control={form.control}
          name="currentPassword"
          label="Senha atual"
          type="password"
          autoComplete="current-password"
        />
        <TextField
          control={form.control}
          name="newPassword"
          label="Nova senha"
          type="password"
          autoComplete="new-password"
        />
        <TextField
          control={form.control}
          name="confirmation"
          label="Repita a nova senha"
          type="password"
          autoComplete="new-password"
        />
        <Button type="submit" disabled={change.isPending}>
          {change.isPending ? "Salvando..." : "Trocar senha"}
        </Button>
      </form>
    </Form>
  );
}
