package br.com.easyinventory.catalog;

/**
 * Quem pode alterar o catálogo, num lugar só. Admin e gerente cadastram para a
 * pizzaria inteira; o atendente só consulta (docs/dominio.md, "Perfis").
 *
 * É uma String constante porque o @PreAuthorize recebe uma expressão SpEL em texto.
 */
final class CatalogAccess {

    static final String CAN_EDIT = "hasAnyRole('ADMIN', 'MANAGER')";

    private CatalogAccess() {
    }
}
