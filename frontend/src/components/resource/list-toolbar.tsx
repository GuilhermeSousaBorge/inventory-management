"use client";

// Barra acima de toda lista de cadastro: busca, "mostrar inativos" e o botão de novo.

import { Search } from "lucide-react";
import type { ReactNode } from "react";
import { Input } from "@/components/ui/input";

type Props = {
  search: string;
  onSearch: (value: string) => void;
  searchPlaceholder: string;
  showInactive: boolean;
  onShowInactive: (value: boolean) => void;
  action?: ReactNode;
};

export function ListToolbar({
  search,
  onSearch,
  searchPlaceholder,
  showInactive,
  onShowInactive,
  action,
}: Props) {
  return (
    <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
      <div className="relative sm:max-w-xs sm:flex-1">
        <Search className="pointer-events-none absolute top-2.5 left-2.5 size-4 text-muted-foreground" />
        <Input
          type="search"
          aria-label="Buscar"
          placeholder={searchPlaceholder}
          className="pl-8"
          value={search}
          onChange={(event) => onSearch(event.target.value)}
        />
      </div>
      <label className="flex items-center gap-2 text-sm">
        <input
          type="checkbox"
          className="size-4 accent-primary"
          checked={showInactive}
          onChange={(event) => onShowInactive(event.target.checked)}
        />
        Mostrar inativos
      </label>
      {action && <div className="sm:ml-auto">{action}</div>}
    </div>
  );
}
