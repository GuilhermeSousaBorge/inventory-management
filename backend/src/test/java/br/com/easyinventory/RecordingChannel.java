package br.com.easyinventory;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

import br.com.easyinventory.notifications.NotificationChannel;
import br.com.easyinventory.notifications.NotificationException;
import br.com.easyinventory.notifications.StockSummary;

/**
 * Canal de avisos dos testes de integração: anota em vez de enviar. @Primary faz o Spring
 * preferir este ao EmailChannel, então nenhum teste tenta falar com um servidor de e-mail.
 *
 * O contexto do Spring é compartilhado entre as classes de teste: quem usa chama reset()
 * antes e procura os avisos pelo e-mail da pessoa.
 */
@TestComponent
@Primary
public class RecordingChannel implements NotificationChannel {

    private final List<StockSummary> sent = new CopyOnWriteArrayList<>();
    private volatile String failingEmail = "";

    @Override
    public void send(StockSummary summary) {
        if (summary.recipientEmail().value().equals(failingEmail)) {
            throw new NotificationException("falha simulada", null);
        }
        sent.add(summary);
    }

    public void reset() {
        sent.clear();
        failingEmail = "";
    }

    /** Faz o envio falhar para este e-mail, até o próximo reset() ou failFor(""). */
    public void failFor(String email) {
        failingEmail = email;
    }

    public List<StockSummary> sentTo(String email) {
        return sent.stream().filter(summary -> summary.recipientEmail().value().equals(email)).toList();
    }
}
