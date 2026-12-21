"use client";

// Nome e perfil do usuário logado, com o botão de sair. Lê do cache do useMe.

import { LogOut } from "lucide-react";
import { Button } from "@/components/ui/button";
import { roleLabels } from "../api";
import { useLogout, useMe } from "../hooks";

export function UserMenu() {
  const { data: user } = useMe();
  const logout = useLogout();

  if (!user) {
    return null;
  }

  return (
    <div className="flex items-center gap-3">
      <div className="text-right text-sm leading-tight">
        <p className="font-medium">{user.name}</p>
        <p className="text-muted-foreground">{roleLabels[user.role]}</p>
      </div>
      <Button
        variant="ghost"
        size="icon"
        aria-label="Sair"
        onClick={() => logout.mutate()}
      >
        <LogOut />
      </Button>
    </div>
  );
}
