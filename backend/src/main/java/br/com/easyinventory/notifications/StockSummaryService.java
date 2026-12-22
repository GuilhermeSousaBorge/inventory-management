package br.com.easyinventory.notifications;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import br.com.easyinventory.alerts.AlertService;
import br.com.easyinventory.alerts.StockAlertResponse;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.users.StockSummaryRecipient;
import br.com.easyinventory.users.UserService;

/**
 * Resumo diário do estoque: um aviso por pessoa e por dia, só quando há item negativo ou
 * abaixo do mínimo nas unidades dela (decisões da F5, ADR 015).
 *
 * Quem está em alerta vem do AlertService, o mesmo do painel do Início, com o alcance da
 * própria pessoa: o e-mail nunca mostra uma unidade que ela não veria na tela.
 *
 * Pode rodar quantas vezes for preciso no mesmo dia: a reserva em stock_summary_deliveries
 * garante que ninguém recebe duas vezes. Se o servidor cair no meio de um envio, a linha
 * fica em SENDING e a pessoa pode ficar sem o resumo daquele dia. É a escolha entre
 * "talvez faltar" e "talvez repetir": os mesmos alertas continuam no Início.
 *
 * Sem @Transactional de propósito: veja StockSummaryDeliveryRepository.
 */
@Service
public class StockSummaryService {

    static final int MAX_ITEMS = 30;

    private static final Logger log = LoggerFactory.getLogger(StockSummaryService.class);

    private final UserService userService;
    private final AlertService alertService;
    private final StockSummaryDeliveryRepository deliveryRepository;
    private final NotificationChannel channel;
    private final Clock clock;

    public StockSummaryService(UserService userService, AlertService alertService,
            StockSummaryDeliveryRepository deliveryRepository, NotificationChannel channel, Clock clock) {
        this.userService = userService;
        this.alertService = alertService;
        this.deliveryRepository = deliveryRepository;
        this.channel = channel;
        this.clock = clock;
    }

    public void sendToday() {
        LocalDate today = LocalDate.now(clock);
        userService.stockSummaryRecipients().forEach(recipient -> sendOnce(recipient, today));
    }

    private void sendOnce(StockSummaryRecipient recipient, LocalDate today) {
        UUID userId = recipient.user().id();
        if (deliveryRepository.claim(UUID.randomUUID(), userId, today) == 0) {
            return;
        }
        deliveryRepository.finish(userId, today, deliver(recipient, today));
    }

    /**
     * Qualquer erro aqui vira FAILED, e não uma exceção: o problema com uma pessoa não pode
     * impedir o resumo das outras. A mensagem do log identifica a
     * pessoa só pelo id.
     */
    private DeliveryStatus deliver(StockSummaryRecipient recipient, LocalDate today) {
        try {
            PageResponse<StockAlertResponse> alerts = alertService.stockAlerts(recipient.user(), null,
                    PageRequest.of(0, MAX_ITEMS));
            if (alerts.totalElements() == 0) {
                return DeliveryStatus.EMPTY;
            }
            channel.send(new StockSummary(today, recipient.name(), recipient.email(), alerts.content(),
                    alerts.totalElements()));
            return DeliveryStatus.SENT;
        } catch (RuntimeException e) {
            log.warn("Resumo do estoque não enviado para o usuário {}", recipient.user().id(), e);
            return DeliveryStatus.FAILED;
        }
    }
}
