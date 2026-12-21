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
 * Rotas de fornecedores. Qualquer perfil lê; admin e gerente escrevem (CatalogAccess.CAN_EDIT).
 */
@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    public PageResponse<SupplierResponse> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
        return supplierService.list(search, active, pageable);
    }

    @GetMapping("/{id}")
    public SupplierResponse get(@PathVariable UUID id) {
        return supplierService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public SupplierResponse create(@RequestBody @Valid SupplierRequest request) {
        return supplierService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public SupplierResponse update(@PathVariable UUID id, @RequestBody @Valid SupplierRequest request) {
        return supplierService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public SupplierResponse deactivate(@PathVariable UUID id) {
        return supplierService.deactivate(id);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(CatalogAccess.CAN_EDIT)
    public SupplierResponse activate(@PathVariable UUID id) {
        return supplierService.activate(id);
    }
}
