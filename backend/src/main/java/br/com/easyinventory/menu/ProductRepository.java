package br.com.easyinventory.menu;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acesso à tabela products. As variações e as fichas vêm depois, em lote, pelo
 * @BatchSize das coleções (uma consulta para as variações da página, outra para as
 * fichas), e não por JOIN FETCH: JOIN FETCH de coleção junto com paginação faz o
 * Hibernate paginar em memória.
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @Query("""
            select p from Product p
            where lower(p.name) like :pattern
              and (:active is null or p.active = :active)
            """)
    Page<Product> search(@Param("pattern") String pattern, @Param("active") Boolean active, Pageable pageable);
}
