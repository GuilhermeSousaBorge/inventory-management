package br.com.easyinventory;

import java.util.UUID;

import org.springframework.boot.test.context.TestComponent;

import br.com.easyinventory.catalog.Category;
import br.com.easyinventory.catalog.CategoryRepository;
import br.com.easyinventory.catalog.Ingredient;
import br.com.easyinventory.catalog.Ingredient.IngredientData;
import br.com.easyinventory.catalog.IngredientRepository;
import br.com.easyinventory.catalog.Supplier;
import br.com.easyinventory.catalog.SupplierRepository;
import br.com.easyinventory.shared.domain.MeasureUnit;

/**
 * Cria cadastros do catálogo direto pelo repositório, para os testes de estoque e compras
 * não dependerem das rotas do catálogo. Nomes com sufixo aleatório pelo mesmo motivo do
 * TestData: alguns testes commitam de verdade e o nome é único no banco.
 */
@TestComponent
public class CatalogFixtures {

    private final CategoryRepository categoryRepository;
    private final IngredientRepository ingredientRepository;
    private final SupplierRepository supplierRepository;

    public CatalogFixtures(CategoryRepository categoryRepository, IngredientRepository ingredientRepository,
            SupplierRepository supplierRepository) {
        this.categoryRepository = categoryRepository;
        this.ingredientRepository = ingredientRepository;
        this.supplierRepository = supplierRepository;
    }

    public Ingredient ingredient(String name, MeasureUnit unit) {
        return ingredient(name, unit, null);
    }

    public Ingredient ingredient(String name, MeasureUnit unit, Supplier defaultSupplier) {
        Category category = categoryRepository.save(Category.create(unique("Categoria"), null));
        return ingredientRepository.save(Ingredient.create(
                new IngredientData(unique(name), null, category, unit, defaultSupplier)));
    }

    public Supplier supplier(String name) {
        return supplierRepository.save(Supplier.create(new Supplier.SupplierData(name, null, null, null, null)));
    }

    private static String unique(String name) {
        return name + " " + UUID.randomUUID().toString().substring(0, 8);
    }
}
