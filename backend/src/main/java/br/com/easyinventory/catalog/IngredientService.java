package br.com.easyinventory.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.Ingredient.IngredientData;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.InvalidDataException;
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

    private final ApplicationEventPublisher events;

    public IngredientService(IngredientRepository ingredientRepository, CategoryService categoryService,
            SupplierService supplierService, ApplicationEventPublisher events) {
        this.ingredientRepository = ingredientRepository;
        this.categoryService = categoryService;
        this.supplierService = supplierService;
        this.events = events;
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
        IngredientResponse created = IngredientResponse.from(ingredientRepository.save(Ingredient.create(data)));
        events.publishEvent(AuditEvent.created(AuditEntity.INGREDIENT, created.id(), created.name(), created));
        return created;
    }

    @Transactional
    public IngredientResponse update(UUID id, IngredientRequest request) {
        Ingredient ingredient = findById(id);
        IngredientResponse before = IngredientResponse.from(ingredient);
        if (ingredientRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw nameTaken();
        }
        IngredientData data = new IngredientData(request.name(), request.description(),
                categoryFor(ingredient, request.categoryId()), request.measureUnit(),
                supplierFor(ingredient, request.defaultSupplierId()));
        ingredient.update(data);
        IngredientResponse after = IngredientResponse.from(ingredient);
        events.publishEvent(AuditEvent.updated(AuditEntity.INGREDIENT, id, after.name(), before, after));
        return after;
    }

    @Transactional
    public IngredientResponse deactivate(UUID id) {
        Ingredient ingredient = findById(id);
        ingredient.deactivate();
        IngredientResponse response = IngredientResponse.from(ingredient);
        events.publishEvent(AuditEvent.of(AuditAction.DEACTIVATED, AuditEntity.INGREDIENT, id, response.name()));
        return response;
    }

    @Transactional
    public IngredientResponse activate(UUID id) {
        Ingredient ingredient = findById(id);
        ingredient.activate();
        IngredientResponse response = IngredientResponse.from(ingredient);
        events.publishEvent(AuditEvent.of(AuditAction.ACTIVATED, AuditEntity.INGREDIENT, id, response.name()));
        return response;
    }

    // ---------- usados por outros módulos ----------

    /**
     * Ingrediente para algo novo (compra, transferência): precisa existir e estar ativo.
     * Responde 400 INVALID_INGREDIENT, e não 404, porque o erro está no corpo da requisição.
     */
    @Transactional(readOnly = true)
    public IngredientSummary requireActive(UUID id) {
        IngredientSummary ingredient = require(id);
        if (ingredient.active()) {
            return ingredient;
        }
        throw new InvalidDataException("O ingrediente %s está desativado".formatted(ingredient.name()),
                "INVALID_INGREDIENT");
    }

    /**
     * Ingrediente que só precisa existir. Perda e ajuste aceitam ingrediente desativado:
     * sem isso, o saldo que sobrou de um item que saiu de linha nunca poderia ser zerado.
     */
    @Transactional(readOnly = true)
    public IngredientSummary require(UUID id) {
        return ingredientRepository.findById(id)
                .map(IngredientSummary::from)
                .orElseThrow(() -> new InvalidDataException("Ingrediente não encontrado", "INVALID_INGREDIENT"));
    }

    /** Vários ingredientes numa consulta só, para montar listas sem uma consulta por linha. */
    @Transactional(readOnly = true)
    public Map<UUID, IngredientSummary> summaries(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return ingredientRepository.findAllById(ids).stream()
                .map(IngredientSummary::from)
                .collect(Collectors.toMap(IngredientSummary::id, Function.identity()));
    }

    /**
     * Fornecedor padrão de cada ingrediente (previsão de compras). Fornecedor desativado
     * fica fora do mapa, porque uma compra nova com ele seria recusada.
     */
    @Transactional(readOnly = true)
    public Map<UUID, CatalogRef> activeDefaultSuppliers(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return ingredientRepository.findWithActiveSupplier(ids).stream()
                .collect(Collectors.toMap(Ingredient::getId, ingredient -> new CatalogRef(
                        ingredient.getDefaultSupplier().getId(), ingredient.getDefaultSupplier().getName())));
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
