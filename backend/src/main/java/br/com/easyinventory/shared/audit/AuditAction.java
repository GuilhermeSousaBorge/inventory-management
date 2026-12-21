package br.com.easyinventory.shared.audit;

/**
 * O que aconteceu num registro da auditoria (docs/dominio.md, "Auditoria"). O nome da
 * constante vai para o banco e para a API; o rótulo em português fica na tela.
 *
 * Fica em shared, e não no módulo audit, porque todo módulo que publica um AuditEvent
 * precisa dele: assim ninguém depende do módulo audit (veja AuditEvent).
 */
public enum AuditAction {
    CREATED,
    UPDATED,
    DEACTIVATED,
    ACTIVATED,
    /** O admin definiu uma senha nova para outra pessoa. */
    PASSWORD_RESET,
    /** A pessoa trocou a própria senha em "Minha conta". */
    PASSWORD_CHANGED,
    /** Compra recebida (deu entrada no estoque). */
    RECEIVED,
    /** Compra cancelada. */
    CANCELED,
    /** Estoque mínimo definido, alterado ou retirado. */
    MINIMUM_CHANGED,
    LOGIN_SUCCEEDED,
    LOGIN_FAILED
}
