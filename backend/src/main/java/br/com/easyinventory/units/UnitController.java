package br.com.easyinventory.units;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;

/**
 * Rotas de unidades. Leitura para qualquer perfil (o service filtra pelo vínculo);
 * escrita só para o admin.
 *
 * @PreAuthorize roda antes do método: se o perfil não bate, o Spring lança
 * AccessDeniedException e o GlobalExceptionHandler devolve 403 com code FORBIDDEN.
 *
 * Desativar e reativar são POST em subrecursos (/deactivate, /activate), e não DELETE,
 * porque nada é apagado: é uma mudança de estado com nome próprio.
 */
@RestController
@RequestMapping("/api/units")
public class UnitController {

    private final UnitService unitService;

    public UnitController(UnitService unitService) {
        this.unitService = unitService;
    }

    @GetMapping
    public PageResponse<UnitResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
        return unitService.list(user, search, active, pageable);
    }

    /**
     * Destinos possíveis de uma transferência: todas as unidades ativas, com id e nome.
     * O gerente pode enviar para uma loja em que não trabalha (decisão da F2), então
     * precisa ver o nome dela aqui, mesmo sem poder abrir o cadastro (GET /{id} dá 404).
     */
    @GetMapping("/transfer-destinations")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PageResponse<UnitSummary> transferDestinations(
            @ParameterObject @PageableDefault(sort = "name", size = 100) Pageable pageable) {
        return unitService.activeSummaries(pageable);
    }

    @GetMapping("/{id}")
    public UnitResponse get(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return unitService.get(user, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse create(@RequestBody @Valid UnitRequest request) {
        return unitService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse update(@PathVariable UUID id, @RequestBody @Valid UnitRequest request) {
        return unitService.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse deactivate(@PathVariable UUID id) {
        return unitService.deactivate(id);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse activate(@PathVariable UUID id) {
        return unitService.activate(id);
    }
}
