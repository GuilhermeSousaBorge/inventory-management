package br.com.easyinventory.orders;

/**
 * Ciclo de um pedido. Só anda para a frente:
 *
 *   PENDING ──start──> IN_PREPARATION ──complete──> COMPLETED
 *      │                     │
 *      └──cancel──> CANCELED <──cancel──┘
 *
 * O estoque baixa na passagem para IN_PREPARATION, e volta (ou vira desperdício) se o
 * pedido for cancelado depois disso. Pedido concluído não pode ser cancelado.
 */
public enum OrderStatus {
    /** Recebido; ainda pode ser editado. Nada saiu do estoque. */
    PENDING,
    /** Na cozinha: a baixa pela ficha técnica já foi feita. */
    IN_PREPARATION,
    /** Entregue ao cliente. Fim do ciclo. */
    COMPLETED,
    /** Desistência, antes ou durante o preparo. */
    CANCELED
}
