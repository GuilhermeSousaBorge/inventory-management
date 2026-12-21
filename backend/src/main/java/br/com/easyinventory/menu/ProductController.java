package br.com.easyinventory.menu;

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
 * Rotas do cardápio. Qualquer perfil lê (o atendente precisa do cardápio para montar o
 * pedido); admin e gerente escrevem (MenuAccess.CAN_EDIT).
 *
 * O produto é salvo inteiro, com variações e fichas, num PUT só: é um formulário só na
 * tela, e as regras (pelo menos uma variação, ficha não vazia) valem para o conjunto.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public PageResponse<ProductResponse> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
        return productService.list(search, active, pageable);
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return productService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MenuAccess.CAN_EDIT)
    public ProductResponse create(@RequestBody @Valid ProductRequest request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(MenuAccess.CAN_EDIT)
    public ProductResponse update(@PathVariable UUID id, @RequestBody @Valid ProductRequest request) {
        return productService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(MenuAccess.CAN_EDIT)
    public ProductResponse deactivate(@PathVariable UUID id) {
        return productService.deactivate(id);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(MenuAccess.CAN_EDIT)
    public ProductResponse activate(@PathVariable UUID id) {
        return productService.activate(id);
    }
}
