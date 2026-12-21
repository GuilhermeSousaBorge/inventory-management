package br.com.easyinventory.catalog;

import java.util.UUID;

/**
 * Referência curta (id e nome) a uma categoria ou a um fornecedor, para aparecer dentro
 * do ingrediente sem mandar o cadastro inteiro.
 */
public record CatalogRef(UUID id, String name) {
}
