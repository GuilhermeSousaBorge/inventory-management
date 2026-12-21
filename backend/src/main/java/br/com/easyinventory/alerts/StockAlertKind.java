package br.com.easyinventory.alerts;

/** Por que o ingrediente está no alerta. O rótulo em português fica na tela. */
public enum StockAlertKind {
    /** Saldo abaixo do estoque mínimo da unidade: hora de repor. */
    BELOW_MINIMUM,
    /** Saldo negativo: os pedidos consumiram mais do que o sistema tinha; precisa de contagem (ADR 013). */
    NEEDS_ADJUSTMENT
}
