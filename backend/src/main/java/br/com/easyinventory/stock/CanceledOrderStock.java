package br.com.easyinventory.stock;

/**
 * O que acontece com os ingredientes de um pedido cancelado durante o preparo. Quem
 * cancela escolhe (decisão da F3, ADR 013); a tela sugere RETURN.
 */
public enum CanceledOrderStock {
    /** Os ingredientes não foram usados e voltam ao estoque (um ORDER_REVERSAL por ingrediente). */
    RETURN,
    /**
     * A pizza já estava montada ou no forno: os ingredientes não voltam de verdade. O
     * estoque não muda, mas a baixa é reclassificada como desperdício (ORDER_REVERSAL
     * seguido de WASTE), para o relatório contar como perda e não como venda.
     */
    DISCARD
}
