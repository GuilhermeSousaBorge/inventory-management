package br.com.easyinventory.auth;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import jakarta.servlet.http.Cookie;

/**
 * Segurança web da API. Em cada requisição protegida:
 *
 *   1. accessTokenFromCookie() acha o JWT no cookie "access_token"
 *   2. jwtDecoder() confere assinatura e validade (falhou = 401, o controller nem roda)
 *   3. CurrentUserConverter busca o usuário no banco (inativo = 401) e transforma o
 *      perfil dele na permissão ROLE_ADMIN, ROLE_MANAGER ou ROLE_ATTENDANT (ADR 009)
 *   4. o controller recebe o CurrentUser em @AuthenticationPrincipal
 *
 * CSRF no padrão "double submit cookie": o cookie XSRF-TOKEN é legível pelo JS e
 * volta no header X-XSRF-TOKEN em toda requisição que altera dados.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
        "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
        "/api/auth/login", "/api/auth/refresh", "/api/auth/logout", "/api/auth/csrf"
    };

    @Bean
    public JwtEncoder jwtEncoder(@Value("${app.jwt.secret}") String secret) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey(secret)));
    }

    /** Confere assinatura e "exp". O algoritmo precisa ser o mesmo do TokenService. */
    @Bean
    public JwtDecoder jwtDecoder(@Value("${app.jwt.secret}") String secret) {
        return NimbusJwtDecoder.withSecretKey(signingKey(secret)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, CurrentUserConverter currentUserConverter)
            throws Exception {
        http
                .csrf(csrf -> csrf.spa())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(accessTokenFromCookie())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(currentUserConverter)));
        return http.build();
    }

    /** HS256 exige chave de no mínimo 256 bits: por isso o JWT_SECRET pede 32+ caracteres. */
    private SecretKey signingKey(String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /**
     * Lê o token só do cookie, nunca do header Authorization (ADR 004).
     * Em /api/auth/* o token é ignorado: um access vencido não pode impedir o refresh.
     */
    private BearerTokenResolver accessTokenFromCookie() {
        return request -> {
            if (request.getRequestURI().startsWith("/api/auth/")) {
                return null;
            }
            Cookie[] cookies = request.getCookies();
            if (cookies == null) {
                return null;
            }
            return Arrays.stream(cookies)
                    .filter(cookie -> AuthController.ACCESS_COOKIE.equals(cookie.getName()))
                    .map(Cookie::getValue)
                    .findFirst()
                    .orElse(null);
        };
    }
}
