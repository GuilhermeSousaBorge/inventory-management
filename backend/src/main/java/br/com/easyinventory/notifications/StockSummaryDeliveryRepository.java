package br.com.easyinventory.notifications;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Acesso à tabela stock_summary_deliveries.
 *
 * Os dois comandos têm @Transactional aqui, e não no service, para cada um fazer commit na
 * hora. O envio do e-mail acontece ENTRE eles, fora de transação: um servidor de e-mail
 * lento não pode segurar uma conexão do banco, e um rollback não desfaz e-mail enviado.
 */
public interface StockSummaryDeliveryRepository extends JpaRepository<StockSummaryDelivery, UUID> {

    /**
     * Reserva o resumo do dia para esta execução. Devolve 1 se conseguiu e 0 se ele já foi
     * tratado (enviado, vazio ou sendo enviado por outra execução).
     *
     * Um comando só, de propósito: com "consulta se já foi; se não, grava", duas execuções
     * simultâneas leriam "não foi" e mandariam dois e-mails. Aqui o índice único faz a
     * segunda cair no ON CONFLICT, que só aceita retomar o que falhou.
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into stock_summary_deliveries (id, user_id, summary_date, status)
            values (:id, :userId, :date, 'SENDING')
            on conflict (user_id, summary_date) do update
                set status = 'SENDING', attempts = stock_summary_deliveries.attempts + 1, updated_at = now()
                where stock_summary_deliveries.status = 'FAILED'
            """, nativeQuery = true)
    int claim(@Param("id") UUID id, @Param("userId") UUID userId, @Param("date") LocalDate date);

    /** Registra como terminou o envio reservado por claim. */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update StockSummaryDelivery d
            set d.status = :status, d.updatedAt = current_timestamp
            where d.userId = :userId and d.summaryDate = :date
            """)
    void finish(@Param("userId") UUID userId, @Param("date") LocalDate date, @Param("status") DeliveryStatus status);

    Optional<StockSummaryDelivery> findByUserIdAndSummaryDate(UUID userId, LocalDate summaryDate);
}
