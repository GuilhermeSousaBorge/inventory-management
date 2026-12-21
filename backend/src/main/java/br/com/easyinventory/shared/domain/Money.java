package br.com.easyinventory.shared.domain;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * Um valor em dinheiro, guardado em centavos (docs/dominio.md: "Valores em dinheiro são
 * guardados em centavos").
 *
 * Por que centavos em long e não BigDecimal em reais: dinheiro só tem 2 casas, e somar
 * inteiros é exato e simples. R$ 12,90 vira 1290. A tela formata.
 *
 * Object Calisthenics: um long solto não diz se é reais, centavos ou quantidade.
 * Aqui não existe valor negativo; desconto, se um dia existir, é outra coisa.
 */
public record Money(long cents) {

    public static final Money ZERO = new Money(0);

    public Money {
        if (cents < 0) {
            throw new InvalidDataException("O valor não pode ser negativo", "INVALID_MONEY");
        }
    }

    public static Money ofCents(long cents) {
        return new Money(cents);
    }

    public Money plus(Money other) {
        // addExact estoura com erro em vez de virar um número negativo em silêncio
        return new Money(Math.addExact(cents, other.cents));
    }

    /** Preço de uma unidade vezes a quantidade (3 pizzas de R$ 50 = R$ 150). */
    public Money times(int quantity) {
        return new Money(Math.multiplyExact(cents, quantity));
    }
}
