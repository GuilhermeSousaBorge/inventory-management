package br.com.easyinventory.units;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acesso à tabela units.
 *
 * As buscas recebem "pattern" já pronto ("%centro%", em minúsculas) e "active" opcional
 * (null = ativas e inativas). Montar o padrão no service deixa a consulta simples.
 */
public interface UnitRepository extends JpaRepository<Unit, UUID> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @Query("""
            select u from Unit u
            where lower(u.name) like :pattern
              and (:active is null or u.active = :active)
            """)
    Page<Unit> search(@Param("pattern") String pattern, @Param("active") Boolean active, Pageable pageable);

    /** Mesma busca, limitada às unidades do usuário (gerente e atendente). */
    @Query("""
            select u from Unit u
            where u.id in :ids
              and lower(u.name) like :pattern
              and (:active is null or u.active = :active)
            """)
    Page<Unit> searchWithin(@Param("ids") Collection<UUID> ids, @Param("pattern") String pattern,
            @Param("active") Boolean active, Pageable pageable);

    List<Unit> findAllByIdIn(Collection<UUID> ids);

    /** Ids das unidades ativas (alerta de estoque do admin, que enxerga todas). */
    @Query("select u.id from Unit u where u.active = true")
    List<UUID> findActiveIds();

    /** Ids de todas as unidades, ativas ou não (relatórios do admin, que consultam o histórico). */
    @Query("select u.id from Unit u")
    List<UUID> findAllIds();
}
