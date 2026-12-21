package br.com.easyinventory.shared.api;

import java.math.BigDecimal;

import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.domain.Quantity;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Uma quantidade como chega na API: { "amount": 1.5, "unit": "KG" }.
 *
 * A pessoa digita na medida que quiser, desde que seja da mesma grandeza do ingrediente
 * (comprou 2 kg de um ingrediente controlado em g: tudo bem). O service converte para a
 * medida base antes de gravar (ADR 011).
 *
 * @Digits(integer = 8): 99.999.999 kg ainda cabe na coluna NUMERIC(14,3) depois de virar
 * gramas (x 1000). Sem esse limite, um número gigante viraria erro 500 do banco.
 * Zero é aceito aqui porque a contagem de um ajuste pode ser zero; movimentos que precisam
 * de quantidade positiva conferem isso na regra.
 */
public record QuantityRequest(
        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = Quantity.SCALE) BigDecimal amount,
        @NotNull MeasureUnit unit) {

    public Quantity toQuantity() {
        return new Quantity(amount, unit);
    }
}
