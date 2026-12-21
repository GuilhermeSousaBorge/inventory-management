package br.com.easyinventory.menu;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.IngredientService;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.menu.Product.ProductData;
import br.com.easyinventory.menu.Product.RecipeLine;
import br.com.easyinventory.menu.Product.VariantData;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.domain.Money;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;

/**
 * Regras do cardápio: produtos, variações e fichas técnicas. Nome do produto único na
 * pizzaria inteira (catálogo único).
 *
 * Ingrediente novo na ficha precisa estar ativo. Ao editar, manter um ingrediente que já
 * estava em alguma ficha do produto é permitido mesmo se ele foi desativado depois (a
 * mesma regra dos ingredientes na F1 e das compras na F2).
 *
 * Também atende o módulo orders (variants), que só conhece o id da variação vendida.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final IngredientService ingredientService;

    private final ApplicationEventPublisher events;

    public ProductService(ProductRepository productRepository, ProductVariantRepository variantRepository,
            IngredientService ingredientService, ApplicationEventPublisher events) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.ingredientService = ingredientService;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(String search, Boolean active, Pageable pageable) {
        Page<Product> page = productRepository.search(SearchPattern.contains(search), active, pageable);
        Map<UUID, IngredientSummary> ingredients = ingredientService.summaries(ingredientIdsOf(page.getContent()));
        return PageResponse.from(page, product -> ProductResponse.from(product, ingredients));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(UUID id) {
        return toResponse(findById(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw nameTaken();
        }
        Product product = Product.create(dataOf(request, Set.of()));
        ProductResponse created = toResponse(productRepository.save(product));
        events.publishEvent(AuditEvent.created(AuditEntity.PRODUCT, created.id(), created.name(), created));
        return created;
    }

    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = findById(id);
        // o "antes" inclui as variações com preço e ficha: mudança de preço aparece na auditoria
        ProductResponse before = toResponse(product);
        if (productRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw nameTaken();
        }
        product.update(dataOf(request, product.ingredientIds()));
        ProductResponse after = toResponse(product);
        events.publishEvent(AuditEvent.updated(AuditEntity.PRODUCT, id, after.name(), before, after));
        return after;
    }

    @Transactional
    public ProductResponse deactivate(UUID id) {
        Product product = findById(id);
        product.deactivate();
        events.publishEvent(AuditEvent.of(AuditAction.DEACTIVATED, AuditEntity.PRODUCT, id, product.getName()));
        return toResponse(product);
    }

    @Transactional
    public ProductResponse activate(UUID id) {
        Product product = findById(id);
        product.activate();
        events.publishEvent(AuditEvent.of(AuditAction.ACTIVATED, AuditEntity.PRODUCT, id, product.getName()));
        return toResponse(product);
    }

    // ---------- usado pelo módulo orders ----------

    /**
     * Variações pelo id, numa consulta só, mesmo as que saíram do cardápio (um pedido
     * antigo continua mostrando o nome delas). Quem monta um pedido novo confere forSale.
     */
    @Transactional(readOnly = true)
    public Map<UUID, VariantSummary> variants(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return variantRepository.findWithProductByIdIn(ids).stream()
                .map(VariantSummary::from)
                .collect(Collectors.toMap(VariantSummary::id, Function.identity()));
    }

    // ---------- apoio ----------

    /** Converte o corpo da requisição: ingredientes conferidos e quantidades na medida base. */
    private ProductData dataOf(ProductRequest request, Set<UUID> keepEvenIfInactive) {
        List<VariantData> variants = request.variants().stream()
                .map(variant -> new VariantData(variant.name(), Money.ofCents(variant.priceCents()),
                        recipeOf(variant.recipe(), keepEvenIfInactive)))
                .toList();
        return new ProductData(request.name(), request.description(), variants);
    }

    private List<RecipeLine> recipeOf(List<RecipeItemRequest> items, Set<UUID> keepEvenIfInactive) {
        return items.stream().map(item -> {
            IngredientSummary ingredient = ingredientFor(item.ingredientId(), keepEvenIfInactive);
            BigDecimal amount = ingredient.toBase(item.quantity().toQuantity());
            if (amount.signum() <= 0) {
                throw new InvalidDataException("A quantidade na ficha precisa ser maior que zero",
                        "INVALID_QUANTITY");
            }
            return new RecipeLine(ingredient.id(), amount);
        }).toList();
    }

    private IngredientSummary ingredientFor(UUID ingredientId, Set<UUID> keepEvenIfInactive) {
        if (keepEvenIfInactive.contains(ingredientId)) {
            return ingredientService.require(ingredientId);
        }
        return ingredientService.requireActive(ingredientId);
    }

    private ProductResponse toResponse(Product product) {
        return ProductResponse.from(product, ingredientService.summaries(product.ingredientIds()));
    }

    /** Os ingredientes de todas as fichas da página, para buscar os nomes numa consulta só. */
    private static Set<UUID> ingredientIdsOf(List<Product> products) {
        Set<UUID> ids = new HashSet<>();
        products.forEach(product -> ids.addAll(product.ingredientIds()));
        return ids;
    }

    private Product findById(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Produto não encontrado", "PRODUCT_NOT_FOUND"));
    }

    private static ConflictException nameTaken() {
        return new ConflictException("Já existe um produto com este nome", "PRODUCT_NAME_TAKEN");
    }
}
