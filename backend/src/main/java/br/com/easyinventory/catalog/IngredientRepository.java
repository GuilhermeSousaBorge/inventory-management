package br.com.easyinventory.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acesso à tabela ingredients.
 *
 * @EntityGraph traz categoria e fornecedor no mesmo SELECT (LEFT JOIN). Sem ele, uma
 * página de 20 ingredientes faria 1 + 20 + 20 consultas (o problema "N+1"). Com
 * relacionamentos ...ToOne, isso funciona junto com a paginação sem problema.
 */
public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @EntityGraph(attributePaths = {"category", "defaultSupplier"})
    Optional<Ingredient> findWithRefsById(UUID id);

    @EntityGraph(attributePaths = {"category", "defaultSupplier"})
    @Query("""
            select i from Ingredient i
            where lower(i.name) like :pattern
              and (:active is null or i.active = :active)
              and (:categoryId is null or i.category.id = :categoryId)
            """)
    Page<Ingredient> search(@Param("pattern") String pattern, @Param("active") Boolean active,
            @Param("categoryId") UUID categoryId, Pageable pageable);

    /** Só os que têm fornecedor padrão ativo, com ele já carregado (JOIN FETCH evita o N+1). */
    @Query("""
            select i from Ingredient i
            join fetch i.defaultSupplier s
            where i.id in :ids
              and s.active = true
            """)
    List<Ingredient> findWithActiveSupplier(@Param("ids") Collection<UUID> ids);
}
