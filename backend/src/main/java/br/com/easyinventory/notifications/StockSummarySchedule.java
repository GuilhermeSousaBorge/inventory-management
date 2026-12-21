package br.com.easyinventory.notifications;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Relógio do resumo diário: a partir das 8h, no fuso da pizzaria.
 *
 * O padrão roda a cada 15 minutos entre 8h e 11h45, e não uma vez só. A primeira rodada
 * trata todo mundo; as outras não fazem nada, a não ser que o servidor estivesse fora do
 * ar às 8h ou que algum envio tenha falhado (StockSummaryService só retoma o que falhou).
 *
 * Só existe com app.notifications.enabled=true. Desligado (o padrão), o backend sobe sem
 * servidor de e-mail configurado, e os testes não disparam nada por conta própria.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class StockSummarySchedule {

    private final StockSummaryService stockSummaryService;

    public StockSummarySchedule(StockSummaryService stockSummaryService) {
        this.stockSummaryService = stockSummaryService;
    }

    /** Campos do cron do Spring: segundo, minuto, hora, dia do mês, mês, dia da semana. */
    @Scheduled(cron = "${app.notifications.stock-summary-cron}", zone = "${app.time-zone}")
    public void sendStockSummary() {
        stockSummaryService.sendToday();
    }
}
