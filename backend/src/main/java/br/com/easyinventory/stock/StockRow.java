package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.easyinventory.shared.domain.MeasureUnit;

/**
 * Uma linha da consulta de estoque: o ingrediente do catálogo com o saldo dele na
 * unidade, quando existe. Vem pronta do banco (projeção "select new ..."), sem carregar
 * entidades, numa consulta só.
 *
 * @param quantity        null quando a unidade nunca movimentou o ingrediente (saldo zero)
 * @param minimumQuantity null quando a unidade não definiu mínimo
 */
public record StockRow(UUID ingredientId, String ingredientName, UUID categoryId, String categoryName,
        MeasureUnit measureUnit, boolean ingredientActive, BigDecimal quantity, BigDecimal minimumQuantity) {
}
