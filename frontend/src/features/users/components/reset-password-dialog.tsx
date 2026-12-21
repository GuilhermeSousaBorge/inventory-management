"use client";

// Admin define uma senha nova para alguém que esqueceu a sua.

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import type { z } from "zod";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { TextField } from "@/components/resource/text-field";
import { Form } from "@/components/ui/form";
import { type ManagedUser, passwordApi } from "../api";
import { resetPasswordSchema } from "../schemas";

type Props = {
  user?: ManagedUser;
  onOpenChange: (open: boolean) => void;
};

export function ResetPasswordDialog({ user, onOpenChange }: Props) {
  const reset = useMutation({
    mutationFn: (password: string) =>
      passwordApi.reset(user?.id ?? "", { password }),
  });
  const form = useForm<z.infer<typeof resetPasswordSchema>>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { password: "" },
  });

  useEffect(() => {
    if (user) {
      form.reset({ password: "" });
    }
  }, [user, form]);

  const onSubmit = form.handleSubmit(({ password }) =>
    reset.mutate(password, {
      onSuccess: () => {
        toast.success("Senha redefinida");
        onOpenChange(false);
      },
      onError: (error) => showApiError(form, error),
    }),
  );

  return (
    <FormDialog
      open={user !== undefined}
      onOpenChange={onOpenChange}
      title={`Redefinir senha de ${user?.name ?? ""}`}
      description="As sessões abertas dessa pessoa serão encerradas."
      isPending={reset.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField
          control={form.control}
          name="password"
          label="Nova senha"
          type="password"
          autoComplete="new-password"
        />
      </Form>
    </FormDialog>
  );
}
