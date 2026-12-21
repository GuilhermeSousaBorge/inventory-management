package br.com.easyinventory.auth;

import static br.com.easyinventory.auth.AuthTestSupport.PASSWORD;
import static br.com.easyinventory.auth.AuthTestSupport.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.users.User;
import br.com.easyinventory.users.UserRepository;
import jakarta.servlet.http.Cookie;

/**
 * POST /api/auth/refresh: troca o refresh token por um novo (rotação).
 *
 * Sem @Transactional de propósito: cada requisição faz commit de verdade, como em
 * produção. Assim o teste de reuso pega se a revogação da família sofrer rollback.
 */
@IntegrationTest
class AuthRefreshTest {

    private static final String EMAIL = "ana@pizzaria.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private TestData testData;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    /**
     * Este teste não é @Transactional (o refresh precisa ver o que o login gravou), então
     * limpa à mão, e só o que é dele. Apagar todos os usuários quebraria na chave
     * estrangeira quando os testes de concorrência, que também commitam, rodam antes: a
     * ordem das classes muda de uma máquina para outra. A auditoria e os tokens saem antes
     * do usuário porque apontam para ele.
     */
    @BeforeEach
    @AfterEach
    void deleteOwnUser() {
        jdbc.update("delete from audit_log where user_id in (select id from users where email = ?)", EMAIL);
        jdbc.update("delete from refresh_tokens where user_id in (select id from users where email = ?)", EMAIL);
        jdbc.update("delete from users where email = ?", EMAIL);
    }

    @Test
    void refreshValidoDevolveCookiesNovosQueFuncionam() throws Exception {
        testData.user(EMAIL, Role.ADMIN);
        Cookie oldRefresh = loginRefreshCookie();

        var response = mockMvc.perform(refresh(oldRefresh))
                .andExpect(status().isNoContent())
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().path("refresh_token", "/api/auth"))
                .andReturn().getResponse();

        assertThat(response.getCookie("refresh_token").getValue()).isNotEqualTo(oldRefresh.getValue());
        mockMvc.perform(get("/api/me").cookie(response.getCookie("access_token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL));
    }

    @Test
    void oAntigoFicaRevogadoEONovoEntraNaMesmaFamilia() throws Exception {
        testData.user(EMAIL, Role.ADMIN);
        Cookie oldRefresh = loginRefreshCookie();

        Cookie newRefresh = mockMvc.perform(refresh(oldRefresh)).andReturn().getResponse().getCookie("refresh_token");

        RefreshToken old = byRaw(oldRefresh.getValue());
        RefreshToken current = byRaw(newRefresh.getValue());
        assertThat(old.isRevoked()).isTrue();
        assertThat(current.isRevoked()).isFalse();
        assertThat(current.getFamilyId()).isEqualTo(old.getFamilyId());
    }

    @Test
    void reusoDeTokenJaTrocadoRevogaAFamiliaInteira() throws Exception {
        testData.user(EMAIL, Role.ADMIN);
        Cookie stolen = loginRefreshCookie();
        Cookie legit = mockMvc.perform(refresh(stolen)).andReturn().getResponse().getCookie("refresh_token");

        mockMvc.perform(refresh(stolen))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        assertThat(byRaw(legit.getValue()).isRevoked()).isTrue();
        mockMvc.perform(refresh(legit)).andExpect(status().isUnauthorized());
    }

    @Test
    void funcionaMesmoComOAccessTokenVencidoNoCookie() throws Exception {
        User user = testData.user(EMAIL, Role.ADMIN);
        Cookie oldRefresh = loginRefreshCookie();

        mockMvc.perform(refresh(oldRefresh).cookie(expiredAccessToken(user)))
                .andExpect(status().isNoContent());
    }

    @Test
    void semCookieOuComValorInventadoVolta401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").with(csrf()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(refresh(new Cookie("refresh_token", "inventado")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRecusadoApagaOsCookiesParaOFrontNaoFicarEmLoop() throws Exception {
        // sem apagar o has_session, o proxy.ts mandaria /login de volta para /inicio sem parar
        mockMvc.perform(refresh(new Cookie("refresh_token", "inventado")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"))
                .andExpect(cookie().maxAge("has_session", 0))
                .andExpect(cookie().maxAge("access_token", 0))
                .andExpect(cookie().maxAge("refresh_token", 0));
    }

    @Test
    void usuarioDesativadoNaoRenovaASessao() throws Exception {
        User user = testData.user(EMAIL, Role.ADMIN);
        Cookie oldRefresh = loginRefreshCookie();
        user.deactivate();
        userRepository.save(user);

        mockMvc.perform(refresh(oldRefresh)).andExpect(status().isUnauthorized());
    }

    private Cookie loginRefreshCookie() throws Exception {
        return mockMvc.perform(login(EMAIL, PASSWORD)).andReturn().getResponse().getCookie("refresh_token");
    }

    private MockHttpServletRequestBuilder refresh(Cookie refreshCookie) {
        return post("/api/auth/refresh").with(csrf()).cookie(refreshCookie);
    }

    private RefreshToken byRaw(String raw) {
        return refreshTokenRepository.findByTokenHash(tokenService.sha256(raw)).orElseThrow();
    }

    private Cookie expiredAccessToken(User user) {
        Instant past = Instant.now().minusSeconds(3600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .issuedAt(past.minusSeconds(900))
                .expiresAt(past)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new Cookie("access_token", token);
    }
}
