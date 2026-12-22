package br.com.easyinventory.users;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.units.UnitSummary;

/**
 * Regras de usuários: gestão pelo admin, troca da própria senha e as consultas que o
 * módulo auth usa para login, refresh e para montar o usuário de cada requisição.
 *
 * A entidade User nunca sai daqui: quem está fora recebe UserResponse ou CurrentUser.
 * Guia: docs/guias/usuarios-e-unidades.md
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final UnitService unitService;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    public UserService(UserRepository userRepository, UnitService unitService, PasswordEncoder passwordEncoder,
            ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.unitService = unitService;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
    }

    // ---------- usado pelo módulo auth ----------

    /**
     * Login: devolve o usuário só se ele existe, está ativo e a senha confere.
     * Vazio nos três casos, para o auth responder sempre a mesma mensagem.
     */
    @Transactional(readOnly = true)
    public Optional<UserResponse> authenticate(Email email, String rawPassword) {
        return userRepository.findByEmail(email)
                .filter(User::isActive)
                .filter(user -> passwordEncoder.matches(rawPassword, user.getPasswordHash()))
                .map(this::toResponse);
    }

    /** Refresh: a sessão só é renovada para usuário que ainda existe e está ativo. */
    @Transactional(readOnly = true)
    public Optional<UserResponse> findActive(UUID id) {
        return userRepository.findById(id).filter(User::isActive).map(this::toResponse);
    }

    /**
     * Chamado em TODA requisição autenticada (ADR 009). Perfil e unidades vêm do banco,
     * não do token: desativar alguém ou mudar o perfil vale na próxima requisição.
     */
    @Transactional(readOnly = true)
    public Optional<CurrentUser> findCurrentUser(UUID id) {
        return userRepository.findWithUnitsById(id)
                .filter(User::isActive)
                .map(user -> new CurrentUser(user.getId(), user.getRole(), user.getUnitIds()));
    }

    /**
     * Nomes de vários usuários numa consulta só, para mostrar "quem fez" em movimentos e
     * compras. Inclui inativos: quem saiu da pizzaria continua no histórico.
     */
    @Transactional(readOnly = true)
    public Map<UUID, UserSummary> summaries(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids).stream()
                .map(UserSummary::from)
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
    }

    // ---------- usuário logado ----------

    @Transactional(readOnly = true)
    public UserResponse getById(UUID id) {
        return toResponse(findById(id));
    }

    @Transactional
    public void changeOwnPassword(CurrentUser current, ChangePasswordRequest request) {
        User user = findById(current.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidDataException("A senha atual não confere", "WRONG_CURRENT_PASSWORD");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        // a senha nunca vai para a auditoria: só o fato de que mudou
        events.publishEvent(AuditEvent.of(AuditAction.PASSWORD_CHANGED, AuditEntity.USER, user.getId(),
                user.getName()));
    }

    /** Liga ou desliga o resumo diário do estoque. Preferência pessoal: não entra na auditoria. */
    @Transactional
    public UserResponse changeNotifications(CurrentUser current, NotificationSettingsRequest request) {
        User user = findById(current.id());
        user.chooseStockSummary(request.stockSummaryEnabled());
        return toResponse(user);
    }

    // ---------- usado pelo módulo notifications ----------

    /**
     * Destinatários do resumo do estoque: admins e gerentes ativos que não desligaram o
     * aviso. O CurrentUser vai junto para o resumo respeitar o mesmo alcance da tela (o
     * gerente só recebe as unidades dele).
     */
    @Transactional(readOnly = true)
    public List<StockSummaryRecipient> stockSummaryRecipients() {
        return userRepository.findStockSummaryRecipients(Set.of(Role.ADMIN, Role.MANAGER)).stream()
                .map(user -> new StockSummaryRecipient(
                        new CurrentUser(user.getId(), user.getRole(), user.getUnitIds()), user.getName(),
                        user.getEmail()))
                .toList();
    }

    // ---------- gestão (só admin; o controller garante) ----------

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String search, Boolean active, Pageable pageable) {
        Page<User> page = userRepository.search(SearchPattern.contains(search), toStatus(active), pageable);
        Map<UUID, UnitSummary> unitNames = unitNamesOf(page.getContent());
        return PageResponse.from(page, user -> UserResponse.from(user, unitNames));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        Email email = new Email(request.email());
        if (userRepository.existsByEmail(email)) {
            throw emailTaken();
        }
        Set<UUID> unitIds = unitIdsOrEmpty(request.unitIds());
        unitService.requireActive(unitIds);
        User user = User.create(request.name(), email, request.role(), unitIds,
                passwordEncoder.encode(request.password()));
        UserResponse created = toResponse(userRepository.save(user));
        events.publishEvent(AuditEvent.created(AuditEntity.USER, created.id(), created.name(), created));
        return created;
    }

    /**
     * Só as unidades acrescentadas precisam estar ativas: se uma unidade antiga do
     * vínculo foi desativada, editar o nome do usuário não pode virar um erro.
     * Mudar o perfil revoga as sessões abertas.
     */
    @Transactional
    public UserResponse update(CurrentUser current, UUID id, UpdateUserRequest request) {
        User user = findById(id);
        UserResponse before = toResponse(user);
        Email email = new Email(request.email());
        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw emailTaken();
        }
        boolean roleChanged = user.getRole() != request.role();
        if (roleChanged && current.id().equals(id)) {
            throw new CannotChangeOwnAccessException("Você não pode mudar o seu próprio perfil");
        }
        Set<UUID> requested = unitIdsOrEmpty(request.unitIds());
        Set<UUID> added = new HashSet<>(requested);
        added.removeAll(user.getUnitIds());
        unitService.requireActive(added);

        user.update(request.name(), email, request.role(), requested);
        if (roleChanged) {
            events.publishEvent(new UserAccessRevokedEvent(id));
        }
        UserResponse after = toResponse(user);
        events.publishEvent(AuditEvent.updated(AuditEntity.USER, id, after.name(), before, after));
        return after;
    }

    @Transactional
    public UserResponse deactivate(CurrentUser current, UUID id) {
        if (current.id().equals(id)) {
            throw new CannotChangeOwnAccessException("Você não pode desativar a si mesmo");
        }
        User user = findById(id);
        user.deactivate();
        events.publishEvent(new UserAccessRevokedEvent(id));
        events.publishEvent(AuditEvent.of(AuditAction.DEACTIVATED, AuditEntity.USER, id, user.getName()));
        return toResponse(user);
    }

    @Transactional
    public UserResponse activate(UUID id) {
        User user = findById(id);
        user.activate();
        events.publishEvent(AuditEvent.of(AuditAction.ACTIVATED, AuditEntity.USER, id, user.getName()));
        return toResponse(user);
    }

    /** Senha redefinida pelo admin: quem estava logado com a senha antiga precisa entrar de novo. */
    @Transactional
    public void resetPassword(UUID id, ResetPasswordRequest request) {
        User user = findById(id);
        user.changePassword(passwordEncoder.encode(request.password()));
        events.publishEvent(new UserAccessRevokedEvent(id));
        events.publishEvent(AuditEvent.of(AuditAction.PASSWORD_RESET, AuditEntity.USER, id, user.getName()));
    }

    // ---------- apoio ----------

    private UserResponse toResponse(User user) {
        return UserResponse.from(user, unitService.summaries(user.getUnitIds()));
    }

    /** Junta as unidades de todos os usuários da página e busca os nomes numa consulta só. */
    private Map<UUID, UnitSummary> unitNamesOf(List<User> users) {
        Set<UUID> all = new HashSet<>();
        users.forEach(user -> all.addAll(user.getUnitIds()));
        return unitService.summaries(all);
    }

    private User findById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado", "USER_NOT_FOUND"));
    }

    private static Set<UUID> unitIdsOrEmpty(Set<UUID> unitIds) {
        if (unitIds == null) {
            return Set.of();
        }
        return unitIds;
    }

    private static UserStatus toStatus(Boolean active) {
        if (active == null) {
            return null;
        }
        if (active) {
            return UserStatus.ACTIVE;
        }
        return UserStatus.INACTIVE;
    }

    private static ConflictException emailTaken() {
        return new ConflictException("Já existe um usuário com este e-mail", "USER_EMAIL_TAKEN");
    }
}
