package br.com.easyinventory.catalog;

import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.Ingredient.IngredientData;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.NotFoundException;

/**
 * Regras de ingredientes. Nome único na pizzaria inteira (catálogo único), categoria
 * obrigatória e fornecedor padrão opcional.
 *
 * Categoria e fornecedor escolhidos precisam estar ativos. Exceção: ao editar, manter
 * a mesma categoria ou o mesmo fornecedor que já foram desativados é permitido, senão
 * nenhum ingrediente antigo poderia ter o nome corrigido.
 */
@Service
public class IngredientService {

    private final IngredientRepository ingredientRepository;
    private final CategoryService categoryService;
    private final SupplierService supplierService;

    public IngredientService(IngredientRepository ingredientRepository, CategoryService categoryService,
            SupplierService supplierService) {
        this.ingredientRepository = ingredientRepository;
        this.categoryService = categoryService;
        this.supplierService = supplierService;
    }

    @Transactional(readOnly = true)
    public PageResponse<IngredientResponse> list(String search, Boolean active, UUID categoryId, Pageable pageable) {
        return PageResponse.from(
                ingredientRepository.search(SearchPattern.contains(search), active, categoryId, pageable),
                IngredientResponse::from);
    }

    @Transactional(readOnly = true)
    public IngredientResponse get(UUID id) {
        return IngredientResponse.from(findById(id));
    }

    @Transactional
    public IngredientResponse create(IngredientRequest request) {
        if (ingredientRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw nameTaken();
        }
        IngredientData data = new IngredientData(request.name(), request.description(),
                categoryService.requireActive(request.categoryId()), request.measureUnit(),
                activeSupplierOrNull(request.defaultSupplierId()));
        return IngredientResponse.from(ingredientRepository.save(Ingredient.create(data)));
    }

    @Transactional
    public IngredientResponse update(UUID id, IngredientRequest request) {
        Ingredient ingredient = findById(id);
        if (ingredientRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw nameTaken();
        }
        IngredientData data = new IngredientData(request.name(), request.description(),
                categoryFor(ingredient, request.categoryId()), request.measureUnit(),
                supplierFor(ingredient, request.defaultSupplierId()));
        ingredient.update(data);
        return IngredientResponse.from(ingredient);
    }

    @Transactional
    public IngredientResponse deactivate(UUID id) {
        Ingredient ingredient = findById(id);
        ingredient.deactivate();
        return IngredientResponse.from(ingredient);
    }

    @Transactional
    public IngredientResponse activate(UUID id) {
        Ingredient ingredient = findById(id);
        ingredient.activate();
        return IngredientResponse.from(ingredient);
    }

    private Category categoryFor(Ingredient ingredient, UUID categoryId) {
        if (ingredient.getCategory().getId().equals(categoryId)) {
            return ingredient.getCategory();
        }
        return categoryService.requireActive(categoryId);
    }

    private Supplier supplierFor(Ingredient ingredient, UUID supplierId) {
        Supplier current = ingredient.getDefaultSupplier();
        if (current != null && Objects.equals(current.getId(), supplierId)) {
            return current;
        }
        return activeSupplierOrNull(supplierId);
    }

    private Supplier activeSupplierOrNull(UUID supplierId) {
        if (supplierId == null) {
            return null;
        }
        return supplierService.requireActive(supplierId);
    }

    private Ingredient findById(UUID id) {
        return ingredientRepository.findWithRefsById(id)
                .orElseThrow(() -> new NotFoundException("Ingrediente não encontrado", "INGREDIENT_NOT_FOUND"));
    }

    private static ConflictException nameTaken() {
        return new ConflictException("Já existe um ingrediente com este nome", "INGREDIENT_NAME_TAKEN");
    }
}
