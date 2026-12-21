"use client";

// Botões "Editar" e "Desativar/Reativar" de uma linha de cadastro.

import { Pencil, Power, PowerOff } from "lucide-react";
import { Button } from "@/components/ui/button";

type Props = {
  name: string;
  active: boolean;
  onEdit: () => void;
  onToggleActive: () => void;
  disabled?: boolean;
};

export function RowActions({
  name,
  active,
  onEdit,
  onToggleActive,
  disabled,
}: Props) {
  return (
    <div className="flex justify-end gap-1">
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label={`Editar ${name}`}
        onClick={onEdit}
      >
        <Pencil />
      </Button>
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label={`${active ? "Desativar" : "Reativar"} ${name}`}
        disabled={disabled}
        onClick={onToggleActive}
      >
        {active ? <PowerOff /> : <Power />}
      </Button>
    </div>
  );
}
