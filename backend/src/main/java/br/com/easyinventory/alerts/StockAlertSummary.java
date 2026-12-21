package br.com.easyinventory.alerts;

/**
 * Totais dos alertas de estoque de quem pergunta (contador do menu e cabeçalho do painel).
 *
 * @param total belowMinimum + needsAdjustment (cada saldo conta uma vez só)
 */
public record StockAlertSummary(long belowMinimum, long needsAdjustment, long total) {
}
