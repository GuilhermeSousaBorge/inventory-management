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
 * Rotas de ingredientes. Qualquer perfil lê; admin e gerente escrevem (CatalogAccess.CAN_EDIT).
 */
@RestController
@RequestMapping("/api/ingredients")
public class IngredientController {

    private final IngredientService ingredientService;

    public IngredientController(IngredientService ingredientService) {
        this.ingredientService = ingredientService;
    }

    @GetMapping
    public PageResponse<IngredientResponse> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) UUID categoryId,
            @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
        return ingredientService.list(search, active, categoryId, pageable);
    }

    @GetMapping("/{id}")
    public IngredientResponse get(@PathVariable UUID id) {
        return ingredientService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public IngredientResponse create(@RequestBody @Valid IngredientRequest request) {
        return ingredientService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public IngredientResponse update(@PathVariable UUID id, @RequestBody @Valid IngredientRequest request) {
        return ingredientService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public IngredientResponse deactivate(@PathVariable UUID id) {
        return ingredientService.deactivate(id);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public IngredientResponse activate(@PathVariable UUID id) {
        return ingredientService.activate(id);
    }
}
