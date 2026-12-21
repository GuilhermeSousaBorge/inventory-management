package br.com.easyinventory.purchases;

/**
 * Quem mexe em compras: admin e gerente (docs/dominio.md, "Perfis"). O atendente não vê
 * compras. Vale para a rota inteira (@PreAuthorize na classe do controller).
 */
final class PurchaseAccess {

    static final String CAN_MANAGE = "hasAnyRole('ADMIN', 'MANAGER')";

    private PurchaseAccess() {
    }
}
