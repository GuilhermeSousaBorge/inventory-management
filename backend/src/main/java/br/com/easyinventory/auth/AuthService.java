package br.com.easyinventory.auth;

import java.time.Duration;
import java.time.ZonedDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public AuthService(UserService userService, RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService, @Value("${app.jwt.refresh-ttl}") Duration refreshTtl) {
        this.userService = userService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.refreshTtl = refreshTtl;
    }

    @Transactional
    public Session login(LoginRequest request) {
        UserResponse user = userService.authenticate(toEmail(request.email()), request.password())
                .orElseThrow(InvalidCredentialsException::new);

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
    private Email toEmail(String value) {
        try {
            return new Email(value);
        } catch (RuntimeException e) {
            throw new InvalidCredentialsException();
        }
    }
}
