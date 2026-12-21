package br.com.easyinventory.notifications;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Envia avisos por e-mail, via SMTP. O JavaMailSender é montado pelo Spring Boot a partir
 * de spring.mail.* (application.yaml), então trocar de provedor (Mailpit em dev, Gmail ou
 * outro em produção) é só trocar variáveis de ambiente.
 *
 * Texto puro, e não HTML: abre em qualquer leitor, e um nome de ingrediente com "<" não
 * vira código na mensagem.
 */
@Component
public class EmailChannel implements NotificationChannel {

    private final JavaMailSender mailSender;
    private final StockSummaryText text;
    private final String from;

    public EmailChannel(JavaMailSender mailSender, StockSummaryText text,
            @Value("${app.notifications.mail-from}") String from) {
        this.mailSender = mailSender;
        this.text = text;
        this.from = from;
    }

    @Override
    public void send(StockSummary summary) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(summary.recipientEmail().value());
        message.setSubject(text.subject(summary));
        message.setText(text.body(summary));
        try {
            mailSender.send(message);
        } catch (MailException e) {
            throw new NotificationException("O servidor de e-mail recusou ou não respondeu", e);
        }
    }
}
