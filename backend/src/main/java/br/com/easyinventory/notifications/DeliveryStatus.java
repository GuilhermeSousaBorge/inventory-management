package br.com.easyinventory.notifications;

/** Em que ponto está o resumo de uma pessoa num dia (tabela stock_summary_deliveries). */
public enum DeliveryStatus {
    /** Reservado: alguém está enviando agora. */
    SENDING,
    SENT,
    /** Não havia nada em alerta na hora do resumo; não se fala mais nisso hoje. */
    EMPTY,
    /** O envio falhou. É o único estado que pode ser tentado de novo. */
    FAILED
}
