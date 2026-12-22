"use client";

// Menu da área logada. Cada link diz quais perfis o veem; o backend continua sendo
// quem garante o acesso (um atendente que digitar /usuarios recebe 403 da API).
//
// O link Estoque ganha um contador com os alertas (abaixo do mínimo + negativos) das
// unidades da pessoa, para ela perceber sem precisar abrir o Início.

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Badge } from "@/components/ui/badge";
import { useStockAlertSummary } from "@/features/alerts/hooks";
import type { Role } from "@/features/auth/api";
import { useMe } from "@/features/auth/hooks";
import { can } from "@/features/auth/permissions";
import { cn } from "@/lib/utils";

type NavLink = {
  href: string;
  label: string;
  visible: (role: Role) => boolean;
  /** Mostra o contador de alertas de estoque ao lado do texto. */
  alerts?: boolean;
};

const everyone = () => true;

const LINKS: NavLink[] = [
  { href: "/inicio", label: "Início", visible: everyone },
  { href: "/pedidos", label: "Pedidos", visible: everyone },
  { href: "/estoque", label: "Estoque", visible: everyone, alerts: true },
  { href: "/movimentacoes", label: "Movimentações", visible: everyone },
  { href: "/compras", label: "Compras", visible: can.managePurchases },
  { href: "/previsao", label: "Previsão", visible: can.viewForecast },
  { href: "/relatorios", label: "Relatórios", visible: can.viewReports },
  { href: "/cardapio", label: "Cardápio", visible: everyone },
  { href: "/ingredientes", label: "Ingredientes", visible: everyone },
  { href: "/categorias", label: "Categorias", visible: everyone },
  { href: "/fornecedores", label: "Fornecedores", visible: everyone },
  { href: "/unidades", label: "Unidades", visible: everyone },
  { href: "/usuarios", label: "Usuários", visible: can.manageUsers },
  { href: "/auditoria", label: "Auditoria", visible: can.viewAudit },
  { href: "/minha-conta", label: "Minha conta", visible: everyone },
];

export function AppNav() {
  const { data: me } = useMe();
  const pathname = usePathname();
  const alerts = useStockAlertSummary();
  const alertCount = alerts.data?.total ?? 0;

  if (!me) {
    return null;
  }

  return (
    <nav aria-label="Principal" className="flex flex-wrap gap-1">
      {LINKS.filter((link) => link.visible(me.role)).map((link) => (
        <Link
          key={link.href}
          href={link.href}
          aria-current={pathname === link.href ? "page" : undefined}
          className={cn(
            "rounded-md px-3 py-1.5 text-sm text-muted-foreground hover:bg-accent hover:text-accent-foreground",
            pathname === link.href && "bg-accent font-medium text-foreground",
          )}
        >
          {link.label}
          {link.alerts && alertCount > 0 && (
            <Badge
              variant="destructive"
              className="ml-1.5"
              aria-label={`${alertCount} alertas de estoque`}
            >
              {alertCount}
            </Badge>
          )}
        </Link>
      ))}
    </nav>
  );
}
