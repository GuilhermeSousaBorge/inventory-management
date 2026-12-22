package br.com.easyinventory.notifications;

import java.time.LocalDate;
import java.util.List;

import br.com.easyinventory.alerts.StockAlertResponse;
import br.com.easyinventory.shared.domain.Email;

/**
 * O resumo de uma pessoa, pronto para qualquer canal escrever do seu jeito.
 *
 * @param alerts os primeiros itens em alerta, negativos primeiro (uma lista enorme não
 *               ajuda num aviso)
 * @param total  quantos itens estão em alerta ao todo, contando os que não couberam
 */
public record StockSummary(LocalDate date, String recipientName, Email recipientEmail,
        List<StockAlertResponse> alerts, long total) {

    long hidden() {
        return total - alerts.size();
    }
}
