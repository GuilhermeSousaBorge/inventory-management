package br.com.easyinventory.notifications;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import br.com.easyinventory.alerts.StockAlertKind;
import br.com.easyinventory.alerts.StockAlertResponse;

/**
 * Escreve o resumo do estoque em português, agrupado por unidade. Separado do EmailChannel
 * para o texto ser testado sem servidor de e-mail e servir a outro canal no futuro.
 */
@Component
public class StockSummaryText {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String appUrl;

    public StockSummaryText(@Value("${app.public-url}") String appUrl) {
        this.appUrl = appUrl;
    }

    public String subject(StockSummary summary) {
        if (summary.total() == 1) {
            return "Estoque: 1 item precisa de atenção";
        }
        return "Estoque: %d itens precisam de atenção".formatted(summary.total());
    }

    public String body(StockSummary summary) {
        StringBuilder body = new StringBuilder();
        body.append("Olá, %s.\n\n".formatted(summary.recipientName()));
        body.append("Estes itens precisavam de atenção em %s:\n".formatted(summary.date().format(DAY)));
        byUnit(summary.alerts()).forEach((unit, alerts) -> {
            body.append("\n%s\n".formatted(unit));
            alerts.forEach(alert -> body.append("- %s\n".formatted(line(alert))));
        });
        if (summary.hidden() > 0) {
            body.append("\nE mais %d no sistema.\n".formatted(summary.hidden()));
        }
        body.append("\nVer o que comprar: %s/previsao\n".formatted(appUrl));
        body.append("Para não receber mais este resumo: %s/minha-conta\n".formatted(appUrl));
        return body.toString();
    }

    /** LinkedHashMap mantém a ordem em que os alertas vieram (negativos primeiro). */
    private static Map<String, List<StockAlertResponse>> byUnit(List<StockAlertResponse> alerts) {
        return alerts.stream().collect(Collectors.groupingBy(alert -> alert.unit().name(), LinkedHashMap::new,
                Collectors.toList()));
    }

    private static String line(StockAlertResponse alert) {
        String symbol = alert.measureUnit().symbol();
        String balance = "%s: %s %s".formatted(alert.ingredient().name(), plain(alert.quantity()), symbol);
        if (alert.kind() == StockAlertKind.NEEDS_ADJUSTMENT) {
            return balance + " (saldo negativo, precisa de ajuste)";
        }
        return "%s (mínimo %s %s)".formatted(balance, plain(alert.minimumQuantity()), symbol);
    }

    /** Vírgula decimal e sem zeros sobrando, como na tela: 1.500 vira "1,5". */
    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
