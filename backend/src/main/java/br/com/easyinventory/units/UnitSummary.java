package br.com.easyinventory.units;

import java.util.UUID;

/**
 * Referência curta a uma unidade (id e nome), para aparecer dentro de outro recurso,
 * como as unidades de um usuário. Evita mandar o cadastro inteiro.
 */
public record UnitSummary(UUID id, String name) {

    static UnitSummary from(Unit unit) {
        return new UnitSummary(unit.getId(), unit.getName());
    }
}
