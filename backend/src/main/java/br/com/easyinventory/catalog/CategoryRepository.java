package br.com.easyinventory.catalog;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acesso à tabela categories. Mesma forma de busca das unidades (pattern + active opcional). */
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @Query("""
            select c from Category c
            where lower(c.name) like :pattern
              and (:active is null or c.active = :active)
            """)
    Page<Category> search(@Param("pattern") String pattern, @Param("active") Boolean active, Pageable pageable);
}
