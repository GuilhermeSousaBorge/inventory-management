package br.com.easyinventory.catalog;

import java.math.BigDecimal;

import br.com.easyinventory.shared.domain.Dimension;
import br.com.easyinventory.shared.domain.MeasureUnit;

/** Uma linha da tabela de conversão, como sai em GET /api/measure-units. */
public record MeasureUnitResponse(MeasureUnit code, String symbol, String label, Dimension dimension,
        MeasureUnit base, BigDecimal factorToBase) {

    static MeasureUnitResponse from(MeasureUnit unit) {
        return new MeasureUnitResponse(unit, unit.symbol(), unit.label(), unit.dimension(), unit.base(),
                unit.factorToBase());
    }
}
