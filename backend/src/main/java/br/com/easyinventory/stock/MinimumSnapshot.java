package br.com.easyinventory.stock;

import br.com.easyinventory.catalog.IngredientSummary;

/**
 * O estoque mínimo como vai para a auditoria: um texto já na medida do ingrediente
 * ("5 kg", e não 5000 g), para quem lê a auditoria entender sem converter nem saber em
 * que medida o ingrediente é controlado.
 *
 * @param minimum null quando a unidade não tem mínimo para o ingrediente
 */
record MinimumSnapshot(String minimum) {

    static MinimumSnapshot of(StockBalance balance, IngredientSummary ingredient) {
        if (balance.getMinimumQuantity() == null) {
            return new MinimumSnapshot(null);
        }
        String amount = ingredient.fromBase(balance.getMinimumQuantity()).stripTrailingZeros().toPlainString()
                .replace('.', ',');
        return new MinimumSnapshot(amount + " " + ingredient.measureUnit().symbol());
    }
}
