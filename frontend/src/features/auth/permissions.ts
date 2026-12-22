// O que cada perfil pode fazer na tela (docs/dominio.md, "Perfis").
//
// Isto só esconde botões e links: é conveniência. Quem garante o acesso é o backend
// (@PreAuthorize), que responde 403 se alguém chamar a API direto.

import type { Role } from "./api";

export const can = {
  manageUnits: (role: Role) => role === "ADMIN",
  manageUsers: (role: Role) => role === "ADMIN",
  editCatalog: (role: Role) => role === "ADMIN" || role === "MANAGER",
  /** Perdas, ajustes, transferências e estoque mínimo (o atendente só consulta). */
  operateStock: (role: Role) => role === "ADMIN" || role === "MANAGER",
  /** Compras: o atendente nem vê. */
  managePurchases: (role: Role) => role === "ADMIN" || role === "MANAGER",
  /** Previsão de compras (F5): quem compra. */
  viewForecast: (role: Role) => role === "ADMIN" || role === "MANAGER",
  /** Resumo diário do estoque por e-mail (F5). */
  receiveStockSummary: (role: Role) => role === "ADMIN" || role === "MANAGER",
  /** Relatórios de consumo, perdas e vendas (F4). */
  viewReports: (role: Role) => role === "ADMIN" || role === "MANAGER",
  /** Auditoria: só o dono (F4). */
  viewAudit: (role: Role) => role === "ADMIN",
};
