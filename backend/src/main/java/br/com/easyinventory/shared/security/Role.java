package br.com.easyinventory.shared.security;

/**
 * Perfis de acesso (ADR 007). O que cada um pode fazer está em docs/dominio.md.
 * Fica em shared porque quase todo módulo precisa saber o perfil de quem chamou.
 */
public enum Role {
    /** Dono: tudo, em todas as unidades. */
    ADMIN,
    /** Gerente: cadastros do catálogo; compras, ajustes, perdas, mínimos e relatórios nas unidades dele. */
    MANAGER,
    /** Atendente: registra pedidos e consulta o estoque das unidades dele. */
    ATTENDANT
}
