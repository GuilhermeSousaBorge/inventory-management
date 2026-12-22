package br.com.easyinventory.notifications;

/**
 * Por onde um aviso sai do sistema. Hoje só existe o e-mail (EmailChannel); o WhatsApp
 * entraria como outra implementação, sem mudar quem decide o que avisar e para quem.
 *
 * É uma das poucas interfaces do projeto: ela fica numa borda externa (docs/arquitetura.md)
 * e também deixa os testes trocarem o envio de verdade por um que só anota.
 */
public interface NotificationChannel {

    /** @throws NotificationException se o aviso não pôde ser entregue ao serviço de envio */
    void send(StockSummary summary);
}
