"use client";

// Criar ou editar um usuário (só admin).
//
// - Na criação, o admin define a senha inicial e a passa à pessoa.
// - As unidades só aparecem para gerente e atendente; o admin enxerga todas.
// - Ao editar a si mesmo, o perfil fica travado (o backend também barra).

import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery } from "@tanstack/react-query";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { FormDialog } from "@/components/resource/form-dialog";
import { showApiError } from "@/components/resource/form-errors";
import { useSaveResource } from "@/components/resource/hooks";
import { TextField } from "@/components/resource/text-field";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { NativeSelect } from "@/components/ui/native-select";
import { roleLabels } from "@/features/auth/api";
import { UNITS_KEY, unitsApi } from "@/features/units/api";
import { type ManagedUser, USERS_KEY, usersApi } from "../api";
import {
  createUserSchema,
  type UserFormValues,
  updateUserSchema,
} from "../schemas";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  user?: ManagedUser;
  isSelf: boolean;
};

const UNIT_OPTIONS = { active: true, size: 100 };

export function UserFormDialog({ open, onOpenChange, user, isSelf }: Props) {
  const save = useSaveResource(USERS_KEY, usersApi);
  const units = useQuery({
    queryKey: [UNITS_KEY, UNIT_OPTIONS],
    queryFn: () => unitsApi.list(UNIT_OPTIONS),
  });
  const form = useForm<UserFormValues>({
    // na edição não há senha: o schema sem o campo é usado; o tipo é o mesmo
    resolver: zodResolver(user ? updateUserSchema : createUserSchema) as never,
    defaultValues: {
      name: "",
      email: "",
      role: "ATTENDANT",
      unitIds: [],
      password: "",
    },
  });
  const role = form.watch("role");

  useEffect(() => {
    if (open) {
      form.reset({
        name: user?.name ?? "",
        email: user?.email ?? "",
        role: user?.role ?? "ATTENDANT",
        unitIds: user?.units.map((unit) => unit.id) ?? [],
        password: "",
      });
    }
  }, [open, user, form]);

  // unidades já vinculadas que foram desativadas continuam aparecendo para poder desmarcar
  const activeUnits = units.data?.content ?? [];
  const linkedInactive = (user?.units ?? []).filter(
    (linked) => !activeUnits.some((unit) => unit.id === linked.id),
  );
  const unitOptions = [
    ...activeUnits,
    ...linkedInactive.map((unit) => ({
      ...unit,
      name: `${unit.name} (inativa)`,
    })),
  ];

  const onSubmit = form.handleSubmit(({ password, ...values }) => {
    const input = user ? values : { ...values, password };
    save.mutate(
      { id: user?.id, input },
      {
        onSuccess: () => {
          toast.success(user ? "Usuário atualizado" : "Usuário criado");
          onOpenChange(false);
        },
        onError: (error) =>
          showApiError(form, error, {
            USER_EMAIL_TAKEN: "email",
            INVALID_EMAIL: "email",
            USER_UNITS_REQUIRED: "unitIds",
            INVALID_UNIT: "unitIds",
            CANNOT_CHANGE_OWN_ACCESS: "role",
          }),
      },
    );
  });

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={user ? "Editar usuário" : "Novo usuário"}
      description={
        user
          ? "Mudar o perfil encerra as sessões abertas da pessoa."
          : "Defina uma senha inicial e passe-a à pessoa. Ela pode trocá-la em Minha conta."
      }
      isPending={save.isPending}
      onSubmit={onSubmit}
    >
      <Form {...form}>
        <TextField control={form.control} name="name" label="Nome" />
        <TextField
          control={form.control}
          name="email"
          label="E-mail"
          type="email"
          autoComplete="off"
        />
        <FormField
          control={form.control}
          name="role"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Perfil</FormLabel>
              <FormControl>
                <NativeSelect {...field} disabled={isSelf}>
                  {Object.entries(roleLabels).map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </NativeSelect>
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        {!user && (
          <TextField
            control={form.control}
            name="password"
            label="Senha inicial"
            type="password"
            autoComplete="new-password"
          />
        )}
        {role !== "ADMIN" && (
          <FormField
            control={form.control}
            name="unitIds"
            render={({ field }) => (
              <FormItem>
                <FormLabel>Unidades</FormLabel>
                <div className="grid gap-2 rounded-md border p-3 sm:grid-cols-2">
                  {unitOptions.length === 0 && (
                    <p className="text-sm text-muted-foreground">
                      Cadastre uma unidade antes.
                    </p>
                  )}
                  {unitOptions.map((unit) => (
                    <label
                      key={unit.id}
                      className="flex items-center gap-2 text-sm"
                    >
                      <input
                        type="checkbox"
                        className="size-4 accent-primary"
                        checked={field.value.includes(unit.id)}
                        onChange={(event) =>
                          field.onChange(
                            event.target.checked
                              ? [...field.value, unit.id]
                              : field.value.filter((id) => id !== unit.id),
                          )
                        }
                      />
                      {unit.name}
                    </label>
                  ))}
                </div>
                <FormMessage />
              </FormItem>
            )}
          />
        )}
      </Form>
    </FormDialog>
  );
}
