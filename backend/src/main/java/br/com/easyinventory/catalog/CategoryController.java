package br.com.easyinventory.catalog;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.api.PageResponse;
import jakarta.validation.Valid;

/**
 * Rotas de categorias. Qualquer perfil lê; admin e gerente escrevem (CatalogAccess.CAN_EDIT).
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public PageResponse<CategoryResponse> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
        return categoryService.list(search, active, pageable);
    }

    @GetMapping("/{id}")
    public CategoryResponse get(@PathVariable UUID id) {
        return categoryService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public CategoryResponse create(@RequestBody @Valid CategoryRequest request) {
        return categoryService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public CategoryResponse update(@PathVariable UUID id, @RequestBody @Valid CategoryRequest request) {
        return categoryService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public CategoryResponse deactivate(@PathVariable UUID id) {
        return categoryService.deactivate(id);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public CategoryResponse activate(@PathVariable UUID id) {
        return categoryService.activate(id);
    }
}
