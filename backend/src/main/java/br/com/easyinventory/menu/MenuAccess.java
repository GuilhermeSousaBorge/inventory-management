package br.com.easyinventory.menu;

/**
 * Quem pode alterar o cardápio, num lugar só. Como o resto do catálogo único, admin e
 * gerente cadastram para a pizzaria inteira; o atendente só consulta, para montar pedidos
 * (docs/dominio.md, "Perfis").
 */
final class MenuAccess {

    static final String CAN_EDIT = "hasAnyRole('ADMIN', 'MANAGER')";

    private MenuAccess() {
    }
}
