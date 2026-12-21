"use client";

// Navegação entre páginas de um PageResponse (page começa em 0 na API; na tela, em 1).

import { ChevronLeft, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";

type Props = {
  page: number;
  totalPages: number;
  totalElements: number;
  onPage: (page: number) => void;
};

export function Pagination({ page, totalPages, totalElements, onPage }: Props) {
  if (totalPages <= 1) {
    return (
      <p className="text-sm text-muted-foreground">
        {totalElements} {totalElements === 1 ? "registro" : "registros"}
      </p>
    );
  }
  return (
    <div className="flex items-center justify-between gap-2 text-sm text-muted-foreground">
      <span>
        {totalElements} registros · página {page + 1} de {totalPages}
      </span>
      <div className="flex gap-1">
        <Button
          variant="outline"
          size="icon-sm"
          aria-label="Página anterior"
          disabled={page === 0}
          onClick={() => onPage(page - 1)}
        >
          <ChevronLeft />
        </Button>
        <Button
          variant="outline"
          size="icon-sm"
          aria-label="Próxima página"
          disabled={page + 1 >= totalPages}
          onClick={() => onPage(page + 1)}
        >
          <ChevronRight />
        </Button>
      </div>
    </div>
  );
}
