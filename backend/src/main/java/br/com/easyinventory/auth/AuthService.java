package br.com.easyinventory.auth;

import java.time.Duration;
import java.time.ZonedDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.domain.Email;

/**
 * Regras da sessão: conferir credenciais, emitir e rotacionar refresh tokens e
 * encerrar a sessão. Não sabe nada de HTTP nem de cookies; isso é do AuthController.
 * Guia: docs/guias/autenticacao.md
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final Duration refreshTtl;

    public AuthService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService, PasswordEncoder passwordEncoder,
            @Value("${app.jwt.refresh-ttl}") Duration refreshTtl) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTtl = refreshTtl;
    }

    @Transactional
    public Session login(LoginRequest request) {
        User user = userRepository.findByEmail(toEmail(request.email()))
                .filter(User::isActive)
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);

        String rawRefresh = tokenService.newRawToken();
        refreshTokenRepository.save(RefreshToken.issue(user.getId(), tokenService.sha256(rawRefresh), nextExpiry()));
        return new Session(UserResponse.from(user), tokenService.createAccessToken(user), rawRefresh);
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
        User user = userRepository.findById(current.getUserId())
                .filter(User::isActive)
                .orElseThrow(InvalidRefreshTokenException::new);

        String newRawRefresh = tokenService.newRawToken();
        refreshTokenRepository.save(current.rotate(tokenService.sha256(newRawRefresh), nextExpiry()));
        return new Session(UserResponse.from(user), tokenService.createAccessToken(user), newRawRefresh);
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
