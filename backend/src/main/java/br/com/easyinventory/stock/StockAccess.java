package br.com.easyinventory.stock;

/**
 * Quem pode mexer no estoque, num lugar só (docs/dominio.md, "Perfis"): admin e gerente
 * registram perdas, ajustes, transferências e estoque mínimo. O atendente só consulta.
 *
 * O perfil é a primeira barreira (@PreAuthorize no controller). A segunda é a unidade:
 * o service sempre chama UnitService.requireAccess, porque um gerente só opera nas
 * unidades a que está vinculado.
 */
final class StockAccess {

    static final String CAN_OPERATE = "hasAnyRole('ADMIN', 'MANAGER')";

    private StockAccess() {
    }
}
