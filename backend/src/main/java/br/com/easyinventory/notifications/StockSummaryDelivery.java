package br.com.easyinventory.notifications;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * O resumo do estoque de uma pessoa num dia. Existe para o mesmo resumo não sair duas
 * vezes, e não para guardar o conteúdo do e-mail.
 *
 * Só leitura no Java: a linha nasce e muda pelos dois comandos SQL do
 * StockSummaryDeliveryRepository, que precisam ser atômicos no banco.
 */
@Entity
@Table(name = "stock_summary_deliveries")
public class StockSummaryDelivery {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private LocalDate summaryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DeliveryStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private ZonedDateTime updatedAt;

    protected StockSummaryDelivery() {
        // exigido pelo JPA
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }
}
