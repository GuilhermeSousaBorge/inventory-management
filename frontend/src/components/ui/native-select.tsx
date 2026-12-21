// Seletor com o <select> nativo do navegador, no estilo do Input.
// Por que nativo: é acessível de graça (teclado, leitor de tela, celular) e funciona
// com react-hook-form como qualquer input. Um select customizado só vale a pena
// quando precisa de busca ou ícones dentro das opções.

import type * as React from "react";

import { cn } from "@/lib/utils";

function NativeSelect({ className, ...props }: React.ComponentProps<"select">) {
  return (
    <select
      data-slot="native-select"
      className={cn(
        "h-9 w-full rounded-md border border-input bg-transparent px-3 py-1 text-base shadow-xs outline-none focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:cursor-not-allowed disabled:opacity-50 aria-invalid:border-destructive md:text-sm",
        className,
      )}
      {...props}
    />
  );
}

export { NativeSelect };
