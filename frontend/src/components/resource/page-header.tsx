// Título e descrição no topo de cada tela da área logada.

import type { ReactNode } from "react";

type Props = { title: string; description?: string; children?: ReactNode };

export function PageHeader({ title, description, children }: Props) {
  return (
    <div className="flex flex-col gap-1">
      <h1 className="text-2xl font-semibold">{title}</h1>
      {description && <p className="text-muted-foreground">{description}</p>}
      {children}
    </div>
  );
}
