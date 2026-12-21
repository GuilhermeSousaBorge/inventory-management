"use client";

// Moldura dos formulários de cadastro: janela, título, botões Cancelar/Salvar.
// O formulário em si (campos e validação) fica na feature e entra como children.

import type { FormEventHandler, ReactNode } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: string;
  description?: string;
  isPending: boolean;
  onSubmit: FormEventHandler<HTMLFormElement>;
  children: ReactNode;
  /** Texto do botão principal; "Salvar" na maioria dos cadastros. */
  submitLabel?: string;
  /** Texto do botão de fechar; "Voltar" quando a ação já é um cancelamento. */
  closeLabel?: string;
};

export function FormDialog({
  open,
  onOpenChange,
  title,
  description,
  isPending,
  onSubmit,
  children,
  submitLabel = "Salvar",
  closeLabel = "Cancelar",
}: Props) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
          <DialogDescription className={description ? "" : "sr-only"}>
            {description ?? title}
          </DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit} className="space-y-4" noValidate>
          {children}
          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                {closeLabel}
              </Button>
            </DialogClose>
            <Button type="submit" disabled={isPending}>
              {isPending ? "Salvando..." : submitLabel}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
