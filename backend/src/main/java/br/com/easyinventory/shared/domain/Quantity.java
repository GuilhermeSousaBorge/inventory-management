package br.com.easyinventory.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * Uma quantidade com a sua medida: "1,5 kg", "200 g", "3 un".
 *
 * Object Calisthenics: um BigDecimal solto não diz se é kg ou g, e somar 1 kg com
 * 200 g como números daria 201. Aqui a conta só acontece depois de converter para a
 * mesma medida, e medidas de grandezas diferentes (kg com L) são recusadas.
 *
 * Usado a partir da F2 (saldo, movimentações, ficha técnica). O banco sempre grava
 * na medida base (toBase()), com 3 casas decimais.
 */
public record Quantity(BigDecimal amount, MeasureUnit unit) {

    /** 3 casas: 0,001 kg = 1 g, e 0,001 g já é menos do que qualquer balança de cozinha mede. */
    public static final int SCALE = 3;

    public Quantity {
        if (amount == null) {
            throw new InvalidDataException("A quantidade não pode ser vazia", "INVALID_QUANTITY");
        }
        if (unit == null) {
            throw new InvalidDataException("A medida não pode ser vazia", "INVALID_MEASURE_UNIT");
        }
        // HALF_UP é o arredondamento "de escola": 0,0005 vira 0,001
        amount = amount.setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static Quantity of(String amount, MeasureUnit unit) {
        return new Quantity(new BigDecimal(amount), unit);
    }

    public static Quantity zero(MeasureUnit unit) {
        return new Quantity(BigDecimal.ZERO, unit);
    }

    /** Converte para a medida base da grandeza (kg vira g, L vira ml). */
    public Quantity toBase() {
        return convertTo(unit.base());
    }

    /**
     * Converte passando pela base: 1,5 kg -> 1500 g -> 1500 g. Arredonda só no fim
     * (no construtor), para não perder precisão no meio da conta.
     */
    public Quantity convertTo(MeasureUnit target) {
        requireCompatible(target);
        BigDecimal inBase = amount.multiply(unit.factorToBase());
        BigDecimal converted = inBase.divide(target.factorToBase(), SCALE, RoundingMode.HALF_UP);
        return new Quantity(converted, target);
    }

    /** O resultado sai na medida deste lado da conta: 1 kg + 200 g = 1,2 kg. */
    public Quantity plus(Quantity other) {
        return new Quantity(amount.add(other.convertTo(unit).amount), unit);
    }

    public Quantity minus(Quantity other) {
        return new Quantity(amount.subtract(other.convertTo(unit).amount), unit);
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    /** Compara pelo valor, não pela escrita: 1 kg é igual a 1000 g. */
    public boolean isSameAmountAs(Quantity other) {
        return compareTo(other) == 0;
    }

    public boolean isLessThan(Quantity other) {
        return compareTo(other) < 0;
    }

    private int compareTo(Quantity other) {
        return toBase().amount.compareTo(other.toBase().amount);
    }

    private void requireCompatible(MeasureUnit target) {
        if (unit.isCompatibleWith(target)) {
            return;
        }
        throw new InvalidDataException(
                "Não dá para converter %s em %s".formatted(unit.symbol(), target.symbol()), "INCOMPATIBLE_UNITS");
    }

    @Override
    public String toString() {
        return amount.stripTrailingZeros().toPlainString() + " " + unit.symbol();
    }
}
