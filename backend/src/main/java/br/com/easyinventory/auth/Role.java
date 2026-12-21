package br.com.easyinventory.auth;

/**
 * Perfis de acesso (ADR 007). O que cada um pode fazer está em docs/dominio.md.
 */
public enum Role {
    /** Dono: tudo, em todas as unidades. */
    ADMIN,
    /** Gerente: compras, ajustes, perdas, mínimos e relatórios nas unidades dele. */
    MANAGER,
    /** Atendente: registra pedidos e consulta o estoque das unidades dele. */
    ATTENDANT
}
