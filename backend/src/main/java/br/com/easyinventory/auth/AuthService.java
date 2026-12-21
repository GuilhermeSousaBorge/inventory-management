package br.com.easyinventory.auth;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.users.UserResponse;
import br.com.easyinventory.users.UserService;

/**
 * Regras da sessão: conferir credenciais, emitir e rotacionar refresh tokens e
 * encerrar a sessão. Não sabe nada de HTTP nem de cookies; isso é do AuthController.
 * Usuários vêm do UserService (módulo users), nunca direto do repositório de outro módulo.
 * Guia: docs/guias/autenticacao.md
 */
@Service
public class AuthService {

    private final UserService userService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenService tokenService;
    private final Duration refreshTtl;
    private final ApplicationEventPublisher events;

    public AuthService(UserService userService, RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService, @Value("${app.jwt.refresh-ttl}") Duration refreshTtl,
            ApplicationEventPublisher events) {
        this.userService = userService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.refreshTtl = refreshTtl;
        this.events = events;
    }

    /**
     * Toda tentativa vai para a auditoria (F4), certa ou errada.
     *
     * noRollbackFor: a senha errada termina numa exceção, e exceção desfaz a transação. Sem
     * esta opção, o registro do "login recusado" seria desfeito junto, justamente o que mais
     * interessa guardar (várias tentativas seguidas indicam alguém chutando senhas). Nada
     * mais é gravado num login recusado, então manter a transação não tem efeito colateral.
     */
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public Session login(LoginRequest request) {
        UserResponse user = toEmail(request.email())
                .flatMap(email -> userService.authenticate(email, request.password()))
                .orElseThrow(() -> {
                    events.publishEvent(AuditEvent.loginFailed(request.email().trim()));
                    return new InvalidCredentialsException();
                });
        events.publishEvent(AuditEvent.loginSucceeded(user.id(), user.email()));

        String rawRefresh = tokenService.newRawToken();
        refreshTokenRepository.save(RefreshToken.issue(user.id(), tokenService.sha256(rawRefresh), nextExpiry()));
        return new Session(user, tokenService.createAccessToken(user.id()), rawRefresh);
    }

    /**
     * Troca o refresh token por um novo. Reuso de um token já trocado indica roubo:
     * a família inteira é revogada e todos precisam entrar de novo.
     * noRollbackFor: a revogação precisa ser gravada mesmo com a exceção.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Session refresh(String rawRefresh) {
        if (rawRefresh == null) {
            throw new InvalidRefreshTokenException();
        }
        RefreshToken current = refreshTokenRepository.findByTokenHash(tokenService.sha256(rawRefresh))
                .orElseThrow(InvalidRefreshTokenException::new);
        if (current.isRevoked()) {
            refreshTokenRepository.findAllByFamilyId(current.getFamilyId()).forEach(RefreshToken::revoke);
            throw new InvalidRefreshTokenException();
        }
        if (current.isExpired()) {
            throw new InvalidRefreshTokenException();
        }
        UserResponse user = userService.findActive(current.getUserId())
                .orElseThrow(InvalidRefreshTokenException::new);

        String newRawRefresh = tokenService.newRawToken();
        refreshTokenRepository.save(current.rotate(tokenService.sha256(newRawRefresh), nextExpiry()));
        return new Session(user, tokenService.createAccessToken(user.id()), newRawRefresh);
    }

    /** Sair sem sessão não é erro: o resultado final é o mesmo. */
    @Transactional
    public void logout(String rawRefresh) {
        if (rawRefresh == null) {
            return;
        }
        refreshTokenRepository.findByTokenHash(tokenService.sha256(rawRefresh)).ifPresent(RefreshToken::revoke);
    }

    private ZonedDateTime nextExpiry() {
        return ZonedDateTime.now().plus(refreshTtl);
    }

    /** E-mail mal formatado no login responde igual a credencial errada. */
    /** E-mail mal formado é só mais um login recusado (vazio), sem explicar o motivo. */
    private Optional<Email> toEmail(String value) {
        try {
            return Optional.of(new Email(value));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
