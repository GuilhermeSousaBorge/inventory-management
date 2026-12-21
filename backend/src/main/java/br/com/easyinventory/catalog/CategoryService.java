package br.com.easyinventory.catalog;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;

/**
 * Regras de categorias. O catálogo é um só para todas as unidades (docs/dominio.md):
 * não há filtro por unidade aqui.
 *
 * Desativar uma categoria não mexe nos ingredientes que já a usam; ela só deixa de
 * poder ser escolhida em ingredientes novos ou editados.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ApplicationEventPublisher events;

    public CategoryService(CategoryRepository categoryRepository, ApplicationEventPublisher events) {
        this.categoryRepository = categoryRepository;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> list(String search, Boolean active, Pageable pageable) {
        return PageResponse.from(categoryRepository.search(SearchPattern.contains(search), active, pageable),
                CategoryResponse::from);
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(UUID id) {
        return CategoryResponse.from(findById(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw nameTaken();
        }
        Category category = categoryRepository.save(Category.create(request.name(), request.description()));
        CategoryResponse created = CategoryResponse.from(category);
        events.publishEvent(AuditEvent.created(AuditEntity.CATEGORY, created.id(), created.name(), created));
        return created;
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryRequest request) {
        Category category = findById(id);
        CategoryResponse before = CategoryResponse.from(category);
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw nameTaken();
        }
        category.update(request.name(), request.description());
        CategoryResponse after = CategoryResponse.from(category);
        events.publishEvent(AuditEvent.updated(AuditEntity.CATEGORY, id, after.name(), before, after));
        return after;
    }

    @Transactional
    public CategoryResponse deactivate(UUID id) {
        Category category = findById(id);
        category.deactivate();
        CategoryResponse response = CategoryResponse.from(category);
        events.publishEvent(AuditEvent.of(AuditAction.DEACTIVATED, AuditEntity.CATEGORY, id, response.name()));
        return response;
    }

    @Transactional
    public CategoryResponse activate(UUID id) {
        Category category = findById(id);
        category.activate();
        CategoryResponse response = CategoryResponse.from(category);
        events.publishEvent(AuditEvent.of(AuditAction.ACTIVATED, AuditEntity.CATEGORY, id, response.name()));
        return response;
    }

    /**
     * Usado pelo IngredientService (mesmo módulo). Devolve a entidade porque o
     * ingrediente precisa dela para o relacionamento; por isso não é público.
     */
    @Transactional(readOnly = true)
    Category requireActive(UUID id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new InvalidDataException("Categoria não encontrada", "INVALID_CATEGORY"));
        if (category.isActive()) {
            return category;
        }
        throw new InvalidDataException("A categoria está desativada", "INVALID_CATEGORY");
    }

    private Category findById(UUID id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Categoria não encontrada", "CATEGORY_NOT_FOUND"));
    }

    private static ConflictException nameTaken() {
        return new ConflictException("Já existe uma categoria com este nome", "CATEGORY_NAME_TAKEN");
    }
}
