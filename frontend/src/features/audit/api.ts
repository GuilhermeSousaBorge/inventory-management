// Chamada de /api/audit (só admin). A auditoria é só leitura: quem grava são os
// próprios services do backend, na mesma transação de cada ação.

import { api } from "@/lib/api/client";
import { type QueryParams, toQueryString } from "@/lib/api/resource";
import type { Schema } from "@/lib/api/types";

export type AuditEntry = Schema<"AuditEntryResponse">;
export type AuditAction = AuditEntry["action"];
export type AuditEntity = AuditEntry["entityType"];
type AuditPage = Schema<"PageResponseAuditEntryResponse">;

export const AUDIT_KEY = "audit";

export const auditApi = {
  list: (params: QueryParams) =>
    api<AuditPage>(`/audit${toQueryString(params)}`),
};

export const auditActionLabels: Record<AuditAction, string> = {
  CREATED: "Criou",
  UPDATED: "Editou",
  DEACTIVATED: "Desativou",
  ACTIVATED: "Reativou",
  PASSWORD_RESET: "Redefiniu a senha",
  PASSWORD_CHANGED: "Trocou a própria senha",
  RECEIVED: "Recebeu",
  CANCELED: "Cancelou",
  MINIMUM_CHANGED: "Mudou o estoque mínimo",
  LOGIN_SUCCEEDED: "Entrou",
  LOGIN_FAILED: "Login recusado",
};

export const auditEntityLabels: Record<AuditEntity, string> = {
  UNIT: "Unidade",
  USER: "Usuário",
  CATEGORY: "Categoria",
  SUPPLIER: "Fornecedor",
  INGREDIENT: "Ingrediente",
  PRODUCT: "Produto",
  PURCHASE: "Compra",
  STOCK_MINIMUM: "Estoque mínimo",
  SESSION: "Acesso",
};
