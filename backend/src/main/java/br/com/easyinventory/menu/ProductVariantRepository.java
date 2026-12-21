package br.com.easyinventory.menu;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Leitura de variações para o módulo orders, que só conhece o id da variação vendida.
 * O JOIN FETCH traz o produto no mesmo SELECT (é ...ToOne, não atrapalha nada); a ficha
 * vem em lote pelo @BatchSize.
 */
public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

    @Query("select v from ProductVariant v join fetch v.product where v.id in :ids")
    List<ProductVariant> findWithProductByIdIn(@Param("ids") Collection<UUID> ids);
}
