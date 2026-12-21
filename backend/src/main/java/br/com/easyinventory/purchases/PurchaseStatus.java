package br.com.easyinventory.purchases;

/**
 * Ciclo de uma compra. Só anda para a frente: PENDING vira RECEIVED ou CANCELED, e daí
 * não sai mais. Recebida não volta a pendente porque o estoque já foi movimentado.
 */
public enum PurchaseStatus {
    /** Pedida ao fornecedor; ainda pode ser editada. */
    PENDING,
    /** Chegou: deu entrada no estoque (um movimento PURCHASE por item). */
    RECEIVED,
    /** Desistiu antes de receber; nada entrou no estoque. */
    CANCELED
}
