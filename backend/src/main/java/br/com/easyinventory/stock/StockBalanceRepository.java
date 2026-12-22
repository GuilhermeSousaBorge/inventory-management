package br.com.easyinventory.stock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/**
 * Acesso à tabela stock_balances.
 *
 * Toda mudança de saldo segue dois passos, sempre nesta ordem:
 *   1. insertIfMissing: garante que a linha existe;
 *   2. findForUpdate: lê a linha travada (SELECT ... FOR UPDATE) até o fim da transação.
 *
 * Por que não "busca; se não achou, cria": duas requisições ao mesmo tempo para um
 * ingrediente que ainda não tem saldo achariam "não existe" e as duas tentariam criar,
 * e a segunda quebraria no índice único. O INSERT ... ON CONFLICT DO NOTHING é atômico
 * no Postgres: a primeira cria, a segunda não faz nada, e as duas seguem para o lock.
 */
public interface StockBalanceRepository extends JpaRepository<StockBalance, UUID> {

    @Modifying
    @Query(value = """
            insert into stock_balances (id, unit_id, ingredient_id, quantity)
            values (:id, :unitId, :ingredientId, 0)
            on conflict (unit_id, ingredient_id) do nothing
            """, nativeQuery = true)
    void insertIfMissing(@Param("id") UUID id, @Param("unitId") UUID unitId, @Param("ingredientId") UUID ingredientId);

    /**
     * Lock pessimista (PESSIMISTIC_WRITE = FOR UPDATE): outra transação que queira mexer
     * no mesmo saldo espera esta terminar. É o que impede duas saídas simultâneas de
     * lerem o mesmo saldo e deixarem o estoque negativo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBalance b where b.unitId = :unitId and b.ingredientId = :ingredientId")
    Optional<StockBalance> findForUpdate(@Param("unitId") UUID unitId, @Param("ingredientId") UUID ingredientId);

    /**
     * Estoque de uma unidade: todos os ingredientes do catálogo, com o saldo quando existe
     * (LEFT JOIN). Assim um ingrediente recém-cadastrado já aparece, com zero.
     *
     * Esta é a única consulta do módulo que lê tabelas do catalog (só leitura): a busca
     * por nome, o filtro por categoria e a paginação precisam acontecer juntos no banco.
     *
     * Ingrediente desativado só aparece se ainda tiver saldo (positivo ou negativo), para
     * ninguém esquecer dele.
     */
    @Query(value = """
            select new br.com.easyinventory.stock.StockRow(i.id, i.name, c.id, c.name, i.measureUnit, i.active,
                   b.quantity, b.minimumQuantity)
            from Ingredient i
            join i.category c
            left join StockBalance b on b.ingredientId = i.id and b.unitId = :unitId
            where lower(i.name) like :pattern
              and (:categoryId is null or c.id = :categoryId)
              and (i.active = true or coalesce(b.quantity, 0) <> 0)
              and (:belowMinimum = false or b.quantity < b.minimumQuantity)
            """, countQuery = """
            select count(i)
            from Ingredient i
            join i.category c
            left join StockBalance b on b.ingredientId = i.id and b.unitId = :unitId
            where lower(i.name) like :pattern
              and (:categoryId is null or c.id = :categoryId)
              and (i.active = true or coalesce(b.quantity, 0) <> 0)
              and (:belowMinimum = false or b.quantity < b.minimumQuantity)
            """)
    Page<StockRow> searchStock(@Param("unitId") UUID unitId, @Param("pattern") String pattern,
            @Param("categoryId") UUID categoryId, @Param("belowMinimum") boolean belowMinimum, Pageable pageable);

    /** A mesma linha da consulta acima, para um ingrediente (resposta de PUT .../minimum). */
    @Query("""
            select new br.com.easyinventory.stock.StockRow(i.id, i.name, c.id, c.name, i.measureUnit, i.active,
                   b.quantity, b.minimumQuantity)
            from Ingredient i
            join i.category c
            left join StockBalance b on b.ingredientId = i.id and b.unitId = :unitId
            where i.id = :ingredientId
            """)
    Optional<StockRow> findRow(@Param("unitId") UUID unitId, @Param("ingredientId") UUID ingredientId);

    /**
     * Alertas de estoque (F4) das unidades informadas: saldo negativo ("precisa de ajuste")
     * ou abaixo do mínimo. Calculado na hora a partir dos saldos, sem tabela de alertas:
     * o alerta some sozinho quando o saldo volta ao normal.
     *
     * Regras:
     *   - negativo entra sempre, mesmo com o ingrediente desativado (alguém precisa contar);
     *   - abaixo do mínimo só para ingrediente ativo (desativado não se repõe), e só onde
     *     há mínimo (b.quantity < null é null no SQL, ou seja, falso);
     *   - os negativos vêm primeiro (são os mais urgentes), depois por nome.
     *
     * Lê ingredients, como searchStock, pelo mesmo motivo: ordenar por nome e paginar no
     * banco.
     */
    @Query(value = """
            select new br.com.easyinventory.stock.StockAlertRow(b.unitId, i.id, i.name, i.measureUnit,
                   b.quantity, b.minimumQuantity)
            from StockBalance b
            join Ingredient i on i.id = b.ingredientId
            where b.unitId in :unitIds
              and (b.quantity < 0 or (i.active = true and b.quantity < b.minimumQuantity))
            order by case when b.quantity < 0 then 0 else 1 end, i.name, b.unitId
            """, countQuery = """
            select count(b)
            from StockBalance b
            join Ingredient i on i.id = b.ingredientId
            where b.unitId in :unitIds
              and (b.quantity < 0 or (i.active = true and b.quantity < b.minimumQuantity))
            """)
    Page<StockAlertRow> findAlerts(@Param("unitIds") Collection<UUID> unitIds, Pageable pageable);

    /** Quantos saldos negativos há nas unidades (o contador do menu). */
    @Query("select count(b) from StockBalance b where b.unitId in :unitIds and b.quantity < 0")
    long countNegative(@Param("unitIds") Collection<UUID> unitIds);

    /** Quantos estão abaixo do mínimo sem estar negativos (mesmas regras de findAlerts). */
    @Query("""
            select count(b)
            from StockBalance b
            join Ingredient i on i.id = b.ingredientId
            where b.unitId in :unitIds
              and b.quantity >= 0
              and i.active = true
              and b.quantity < b.minimumQuantity
            """)
    long countBelowMinimum(@Param("unitIds") Collection<UUID> unitIds);

    /** Saldo e mínimo de tudo o que a unidade já movimentou (previsão de compras, F5). */
    @Query("""
            select new br.com.easyinventory.stock.StockLevel(b.ingredientId, b.quantity, b.minimumQuantity)
            from StockBalance b
            where b.unitId = :unitId
            """)
    List<StockLevel> findLevels(@Param("unitId") UUID unitId);
}
