package br.com.easyinventory.stock;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acesso à tabela stock_movements. Só insere e lê: movimento não muda depois de gravado.
 *
 * Os filtros opcionais seguem o padrão "(:x is null or campo = :x)". O período é
 * [from, to): inclui o início e exclui o fim, para "dia 1 a dia 2" não contar duas vezes
 * o que aconteceu à meia-noite.
 *
 * O período não usa esse padrão: com data nula, o driver do Postgres não sabe o tipo do
 * parâmetro e a consulta falha ("could not determine data type of parameter"). Por isso
 * from e to chegam sempre preenchidos; o service troca "sem limite" por datas extremas.
 */
public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    @Query("""
            select m from StockMovement m
            where m.unitId = :unitId
              and (:ingredientId is null or m.ingredientId = :ingredientId)
              and (:type is null or m.type = :type)
              and (:orderId is null or m.orderId = :orderId)
              and m.createdAt >= :from
              and m.createdAt < :to
            """)
    Page<StockMovement> search(@Param("unitId") UUID unitId, @Param("ingredientId") UUID ingredientId,
            @Param("type") MovementType type, @Param("orderId") UUID orderId, @Param("from") ZonedDateTime from,
            @Param("to") ZonedDateTime to, Pageable pageable);

    /** As baixas de um pedido, que o estorno devolve exatamente (sem recalcular pela ficha). */
    List<StockMovement> findByOrderIdAndType(UUID orderId, MovementType type);
}
