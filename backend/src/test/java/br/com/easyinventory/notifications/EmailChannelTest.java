package br.com.easyinventory.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import br.com.easyinventory.alerts.StockAlertKind;
import br.com.easyinventory.alerts.StockAlertResponse;
import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.units.UnitSummary;

/** O e-mail montado a partir do resumo, com o servidor de e-mail simulado. */
class EmailChannelTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailChannel channel = new EmailChannel(mailSender,
            new StockSummaryText("https://app.pizzaria.com"), "estoque@pizzaria.com");

    @Test
    void escreveOsItensPorUnidadeELinksDoSistema() {
        channel.send(summary(3));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        SimpleMailMessage message = sent.getValue();
        assertThat(message.getFrom()).isEqualTo("estoque@pizzaria.com");
        assertThat(message.getTo()).containsExactly("ana@pizzaria.com");
        assertThat(message.getSubject()).isEqualTo("Estoque: 3 itens precisam de atenção");
        assertThat(message.getText()).isEqualTo("""
                Olá, Ana.

                Estes itens precisavam de atenção em 21/12/2026:

                Centro
                - Farinha: -2 kg (saldo negativo, precisa de ajuste)

                Norte
                - Mussarela: 1,5 kg (mínimo 10 kg)

                E mais 1 no sistema.

                Ver o que comprar: https://app.pizzaria.com/previsao
                Para não receber mais este resumo: https://app.pizzaria.com/minha-conta
                """);
    }

    @Test
    void falhaDoServidorViraNotificationException() {
        doThrow(new MailSendException("fora do ar")).when(mailSender).send(any(SimpleMailMessage.class));
        StockSummary summary = summary(2);
        assertThatThrownBy(() -> channel.send(summary)).isInstanceOf(NotificationException.class);
    }

    private static StockSummary summary(long total) {
        return new StockSummary(LocalDate.of(2026, 12, 21), "Ana", new Email("ana@pizzaria.com"), List.of(
                alert("Centro", "Farinha", "-2.000", null, StockAlertKind.NEEDS_ADJUSTMENT),
                alert("Norte", "Mussarela", "1.500", "10.000", StockAlertKind.BELOW_MINIMUM)), total);
    }

    private static StockAlertResponse alert(String unit, String ingredient, String quantity, String minimum,
            StockAlertKind kind) {
        return new StockAlertResponse(new UnitSummary(UUID.randomUUID(), unit),
                new CatalogRef(UUID.randomUUID(), ingredient), MeasureUnit.KG, new BigDecimal(quantity),
                minimum == null ? null : new BigDecimal(minimum), kind);
    }
}
