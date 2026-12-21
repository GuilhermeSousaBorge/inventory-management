package br.com.easyinventory.catalog;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.domain.Quantity;
import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * O que os outros módulos (estoque, compras) precisam saber de um ingrediente, sem
 * receber a entidade. Assim o módulo stock não depende das entidades do catalog, só do
 * IngredientService (docs/arquitetura.md: módulos conversam pelo Service).
 *
 * Também concentra a conversão de quantidades do ingrediente: o banco guarda na medida
 * base (g, ml, un) e a tela mostra na medida do ingrediente (ADR 011).
 */
public record IngredientSummary(UUID id, String name, MeasureUnit measureUnit, boolean active) {

    static IngredientSummary from(Ingredient ingredient) {
        return new IngredientSummary(ingredient.getId(), ingredient.getName(), ingredient.getMeasureUnit(),
                ingredient.isActive());
    }

    /**
     * Converte o que a pessoa digitou para a medida base, recusando outra grandeza:
     * "2 L" de farinha (controlada em kg) é erro INCOMPATIBLE_UNITS.
     */
    public BigDecimal toBase(Quantity quantity) {
        if (!measureUnit.isCompatibleWith(quantity.unit())) {
            throw new InvalidDataException("%s é controlado em %s; não dá para usar %s".formatted(name,
                    measureUnit.symbol(), quantity.unit().symbol()), "INCOMPATIBLE_UNITS");
        }
        return quantity.toBase().amount();
    }

    /** O contrário: um número gravado na base, convertido para a medida em que o ingrediente aparece. */
    public BigDecimal fromBase(BigDecimal baseAmount) {
        return new Quantity(baseAmount, measureUnit.base()).convertTo(measureUnit).amount();
    }
}
