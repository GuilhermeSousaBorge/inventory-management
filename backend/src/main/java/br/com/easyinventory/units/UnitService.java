package br.com.easyinventory.units;

import java.util.Collection;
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

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;
import br.com.easyinventory.shared.security.CurrentUser;

/**
 * Regras de unidades e do escopo por unidade.
 *
 * Quem cria e edita é só o admin (o controller garante com @PreAuthorize). A leitura é
 * de todos, mas gerente e atendente só enxergam as próprias unidades: o filtro mora
 * aqui, e não no controller, para nenhuma rota nova esquecer dele.
 *
 * requireAccess() é a porta que os módulos da F2 em diante usam antes de mexer em
 * estoque, compra ou pedido de uma unidade.
 */
@Service
public class UnitService {

    private final UnitRepository unitRepository;
    private final ApplicationEventPublisher events;

    public UnitService(UnitRepository unitRepository, ApplicationEventPublisher events) {
        this.unitRepository = unitRepository;
        this.events = events;
    }

    /**
     * Admin vê todas; os demais só as suas e só as ativas (unidade desativada não opera).
     * O parâmetro active do admin filtra; para os outros ele é ignorado.
     */
    @Transactional(readOnly = true)
    public PageResponse<UnitResponse> list(CurrentUser user, String search, Boolean active, Pageable pageable) {
        String pattern = SearchPattern.contains(search);
        if (user.isAdmin()) {
            return PageResponse.from(unitRepository.search(pattern, active, pageable), UnitResponse::from);
        }
        Page<Unit> own = unitRepository.searchWithin(user.unitIds(), pattern, true, pageable);
        return PageResponse.from(own, UnitResponse::from);
    }

    /** Todas as unidades ativas, só id e nome (destinos de transferência). */
    @Transactional(readOnly = true)
    public PageResponse<UnitSummary> activeSummaries(Pageable pageable) {
        return PageResponse.from(unitRepository.search("%", true, pageable), UnitSummary::from);
    }

    @Transactional(readOnly = true)
    public UnitResponse get(CurrentUser user, UUID id) {
        return UnitResponse.from(findAccessible(user, id));
    }

    @Transactional
    public UnitResponse create(UnitRequest request) {
        if (unitRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw nameTaken();
        }
        UnitResponse created = UnitResponse.from(unitRepository.save(Unit.create(request.name(), request.address())));
        events.publishEvent(AuditEvent.created(AuditEntity.UNIT, created.id(), created.name(), created));
        return created;
    }

    /**
     * Sem save(): a entidade veio do banco dentro desta transação, então o JPA percebe a
     * mudança sozinho e grava no commit ("dirty checking").
     */
    @Transactional
    public UnitResponse update(UUID id, UnitRequest request) {
        Unit unit = findById(id);
        UnitResponse before = UnitResponse.from(unit);
        if (unitRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw nameTaken();
        }
        unit.update(request.name(), request.address());
        UnitResponse after = UnitResponse.from(unit);
        events.publishEvent(AuditEvent.updated(AuditEntity.UNIT, id, after.name(), before, after));
        return after;
    }

    @Transactional
    public UnitResponse deactivate(UUID id) {
        Unit unit = findById(id);
        unit.deactivate();
        UnitResponse response = UnitResponse.from(unit);
        events.publishEvent(AuditEvent.of(AuditAction.DEACTIVATED, AuditEntity.UNIT, id, response.name()));
        return response;
    }

    @Transactional
    public UnitResponse activate(UUID id) {
        Unit unit = findById(id);
        unit.activate();
        UnitResponse response = UnitResponse.from(unit);
        events.publishEvent(AuditEvent.of(AuditAction.ACTIVATED, AuditEntity.UNIT, id, response.name()));
        return response;
    }

    /**
     * Garante que a unidade existe, está ativa e o usuário trabalha nela. Fora do alcance
     * responde 404, e não 403: assim ninguém descobre ids de unidades alheias.
     */
    @Transactional(readOnly = true)
    public void requireAccess(CurrentUser user, UUID unitId) {
        Unit unit = findAccessible(user, unitId);
        if (unit.isActive()) {
            return;
        }
        throw new InvalidDataException("A unidade está desativada", "UNIT_INACTIVE");
    }

    /**
     * Para leituras (saldo, histórico, compras): a unidade precisa estar no alcance do
     * usuário. O admin enxerga também as desativadas, para consultar o histórico delas;
     * gerente e atendente não veem unidade desativada (como na lista de unidades).
     */
    @Transactional(readOnly = true)
    public void requireVisible(CurrentUser user, UUID unitId) {
        Unit unit = findAccessible(user, unitId);
        if (unit.isActive() || user.isAdmin()) {
            return;
        }
        throw notFound();
    }

    /** Destino de uma transferência: qualquer unidade ativa, mesmo fora do vínculo de quem envia. */
    @Transactional(readOnly = true)
    public UnitSummary requireActiveSummary(UUID unitId) {
        Unit unit = unitRepository.findById(unitId).filter(Unit::isActive)
                .orElseThrow(() -> new InvalidDataException("Unidade inexistente ou desativada", "INVALID_UNIT"));
        return UnitSummary.from(unit);
    }

    /** Usado ao vincular usuários: toda unidade nova no vínculo precisa existir e estar ativa. */
    @Transactional(readOnly = true)
    public void requireActive(Set<UUID> unitIds) {
        if (unitIds.isEmpty()) {
            return;
        }
        long activeFound = unitRepository.findAllByIdIn(unitIds).stream().filter(Unit::isActive).count();
        if (activeFound == unitIds.size()) {
            return;
        }
        throw new InvalidDataException("Unidade inexistente ou desativada", "INVALID_UNIT");
    }

    /**
     * As unidades em operação que a pessoa enxerga: todas as ativas para o admin; as ativas
     * do vínculo para os demais. É o alcance dos alertas de estoque (F4): unidade
     * desativada não opera, então não tem o que repor.
     */
    @Transactional(readOnly = true)
    public Set<UUID> activeIdsVisibleTo(CurrentUser user) {
        if (user.isAdmin()) {
            return Set.copyOf(unitRepository.findActiveIds());
        }
        return activeAmong(user.unitIds());
    }

    /**
     * As unidades cujo histórico a pessoa pode consultar (relatórios): o admin, todas,
     * inclusive as desativadas; os demais, as ativas do vínculo (mesma regra de
     * requireVisible).
     */
    @Transactional(readOnly = true)
    public Set<UUID> idsVisibleTo(CurrentUser user) {
        if (user.isAdmin()) {
            return Set.copyOf(unitRepository.findAllIds());
        }
        return activeAmong(user.unitIds());
    }

    private Set<UUID> activeAmong(Set<UUID> unitIds) {
        if (unitIds.isEmpty()) {
            return Set.of();
        }
        return unitRepository.findAllByIdIn(unitIds).stream().filter(Unit::isActive).map(Unit::getId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Nomes de várias unidades numa consulta só (evita uma consulta por usuário numa lista). */
    @Transactional(readOnly = true)
    public Map<UUID, UnitSummary> summaries(Collection<UUID> unitIds) {
        if (unitIds.isEmpty()) {
            return Map.of();
        }
        return unitRepository.findAllByIdIn(unitIds).stream()
                .map(UnitSummary::from)
                .collect(Collectors.toMap(UnitSummary::id, Function.identity()));
    }

    private Unit findAccessible(CurrentUser user, UUID id) {
        if (!user.canAccessUnit(id)) {
            throw notFound();
        }
        return findById(id);
    }

    private Unit findById(UUID id) {
        return unitRepository.findById(id).orElseThrow(UnitService::notFound);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Unidade não encontrada", "UNIT_NOT_FOUND");
    }

    private static ConflictException nameTaken() {
        return new ConflictException("Já existe uma unidade com este nome", "UNIT_NAME_TAKEN");
    }
}
