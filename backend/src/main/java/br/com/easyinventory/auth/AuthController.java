package br.com.easyinventory.auth;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.users.UserResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;

/**
 * Login, refresh e logout. Os tokens só trafegam em cookies HttpOnly (ADR 004).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final String ACCESS_COOKIE = "access_token";
    static final String REFRESH_COOKIE = "refresh_token";
    /**
     * Marcador sem segredo, com a mesma validade do refresh. O refresh_token só é
     * enviado para /api/auth, então o proxy.ts do Next usa este cookie para saber
     * se ainda existe sessão quando o access_token já expirou.
     */
    static final String SESSION_COOKIE = "has_session";
    private static final String REFRESH_PATH = "/api/auth";

    private final AuthService authService;
    private final boolean cookieSecure;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public AuthController(AuthService authService,
            @Value("${app.cookie.secure}") boolean cookieSecure,
            @Value("${app.jwt.access-ttl}") Duration accessTtl,
            @Value("${app.jwt.refresh-ttl}") Duration refreshTtl) {
        this.authService = authService;
        this.cookieSecure = cookieSecure;
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@RequestBody @Valid LoginRequest request) {
        Session session = authService.login(request);
        return ResponseEntity.ok()
                .headers(sessionCookies(session))
                .body(session.user());
    }

    @PostMapping("/refresh")
    @ApiResponse(responseCode = "204", description = "Sessão renovada; cookies novos no Set-Cookie")
    public ResponseEntity<Void> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        Session session = authService.refresh(refreshToken);
        return ResponseEntity.noContent()
                .headers(sessionCookies(session))
                .build();
    }

    @PostMapping("/logout")
    @ApiResponse(responseCode = "204", description = "Sessão encerrada e cookies apagados")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent().headers(clearedCookies()).build();
    }

    /**
     * Refresh recusado (sessão vencida, revogada ou usuário desativado): além do 401, apaga
     * os cookies. Sem isso o has_session continuaria no navegador, o proxy.ts mandaria
     * quem está em /login de volta para /inicio, a API daria 401 de novo e a tela ficaria
     * num vaivém sem fim entre as duas páginas.
     *
     * Um @ExceptionHandler dentro do controller vale só para as rotas dele e tem
     * prioridade sobre o GlobalExceptionHandler.
     */
    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ProblemDetail> invalidRefresh(InvalidRefreshTokenException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
        problem.setProperty("code", ex.getCode());
        return ResponseEntity.status(ex.getStatus()).headers(clearedCookies()).body(problem);
    }

    /**
     * Entrega o cookie XSRF-TOKEN. O front chama uma vez antes do primeiro POST.
     * Ler o token é o que força o Spring a gravar o cookie (ele é carregado sob demanda).
     */
    @GetMapping("/csrf")
    @ApiResponse(responseCode = "204", description = "Cookie XSRF-TOKEN gravado")
    public ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
        csrfToken.getToken();
        return ResponseEntity.noContent().build();
    }

    private HttpHeaders clearedCookies() {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, cookie(ACCESS_COOKIE, "", "/", Duration.ZERO).toString());
        headers.add(HttpHeaders.SET_COOKIE, cookie(REFRESH_COOKIE, "", REFRESH_PATH, Duration.ZERO).toString());
        headers.add(HttpHeaders.SET_COOKIE, cookie(SESSION_COOKIE, "", "/", Duration.ZERO).toString());
        return headers;
    }

    private HttpHeaders sessionCookies(Session session) {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, cookie(ACCESS_COOKIE, session.accessToken(), "/", accessTtl).toString());
        headers.add(HttpHeaders.SET_COOKIE,
                cookie(REFRESH_COOKIE, session.refreshToken(), REFRESH_PATH, refreshTtl).toString());
        headers.add(HttpHeaders.SET_COOKIE, cookie(SESSION_COOKIE, "1", "/", refreshTtl).toString());
        return headers;
    }

    private ResponseCookie cookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
