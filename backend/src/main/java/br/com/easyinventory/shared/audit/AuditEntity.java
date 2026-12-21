package br.com.easyinventory.shared.audit;

/**
 * Tipo do registro que a ação afetou. Junto com o id, diz "qual" registro foi mexido;
 * o módulo audit não conhece as tabelas dos outros módulos, só este código.
 */
public enum AuditEntity {
    UNIT,
    USER,
    CATEGORY,
    SUPPLIER,
    INGREDIENT,
    PRODUCT,
    PURCHASE,
    /** Estoque mínimo de um ingrediente numa unidade (o id é o do ingrediente). */
    STOCK_MINIMUM,
    /** Entrada no sistema (login); o id é o do usuário, quando o e-mail existe. */
    SESSION
}
