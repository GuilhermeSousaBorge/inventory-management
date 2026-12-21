package br.com.easyinventory.catalog;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.easyinventory.shared.domain.Cnpj;

/** Acesso à tabela suppliers. A busca procura no nome e no nome do contato. */
public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

    boolean existsByCnpj(Cnpj cnpj);

    boolean existsByCnpjAndIdNot(Cnpj cnpj, UUID id);

    @Query("""
            select s from Supplier s
            where (lower(s.name) like :pattern or lower(coalesce(s.contactName, '')) like :pattern)
              and (:active is null or s.active = :active)
            """)
    Page<Supplier> search(@Param("pattern") String pattern, @Param("active") Boolean active, Pageable pageable);
}
