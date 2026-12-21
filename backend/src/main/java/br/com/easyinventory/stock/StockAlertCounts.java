package br.com.easyinventory.stock;

/**
 * Quantos saldos estão em alerta, separados por motivo. Um saldo negativo conta só em
 * needsAdjustment, mesmo que também esteja abaixo do mínimo, para não contar duas vezes.
 */
public record StockAlertCounts(long belowMinimum, long needsAdjustment) {

    public long total() {
        return belowMinimum + needsAdjustment;
    }
}
