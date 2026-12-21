package br.com.easyinventory;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.test.context.TestComponent;

import br.com.easyinventory.menu.Product;
import br.com.easyinventory.menu.Product.ProductData;
import br.com.easyinventory.menu.Product.RecipeLine;
import br.com.easyinventory.menu.Product.VariantData;
import br.com.easyinventory.menu.ProductRepository;
import br.com.easyinventory.shared.domain.Money;

/**
 * Cria produtos do cardápio direto pelo repositório, para os testes de pedidos não
 * dependerem das rotas do cardápio. Uma variação "Única" por produto, que é o que quase
 * todo teste precisa. Nome com sufixo aleatório pelo mesmo motivo do CatalogFixtures.
 */
@TestComponent
public class MenuFixtures {

    private final ProductRepository productRepository;

    public MenuFixtures(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** Devolve o id da variação, que é o que o pedido usa. Quantidades na medida base (g, ml, un). */
    public UUID variant(String productName, long priceCents, RecipeLine... recipe) {
        VariantData variant = new VariantData("Única", Money.ofCents(priceCents), List.of(recipe));
        String name = productName + " " + UUID.randomUUID().toString().substring(0, 8);
        Product product = productRepository.save(Product.create(new ProductData(name, null, List.of(variant))));
        return product.getActiveVariants().getFirst().getId();
    }

    public static RecipeLine line(UUID ingredientId, String baseQuantity) {
        return new RecipeLine(ingredientId, new BigDecimal(baseQuantity));
    }
}
