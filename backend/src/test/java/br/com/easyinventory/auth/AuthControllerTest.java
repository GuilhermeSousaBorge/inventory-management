package br.com.easyinventory.auth;

import static br.com.easyinventory.auth.AuthTestSupport.PASSWORD;
import static br.com.easyinventory.auth.AuthTestSupport.activeUser;
import static br.com.easyinventory.auth.AuthTestSupport.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.IntegrationTest;
import jakarta.servlet.http.Cookie;

/** POST /api/auth/login, POST /api/auth/logout e GET /api/me. */
@IntegrationTest
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void loginCorretoGravaOsDoisCookiesEDevolveOUsuario() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.MANAGER);

        mockMvc.perform(login("ana@pizzaria.com", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@pizzaria.com"))
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().path("access_token", "/"))
                .andExpect(cookie().maxAge("access_token", 15 * 60))
                .andExpect(cookie().sameSite("access_token", "Lax"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/api/auth"))
                .andExpect(cookie().maxAge("refresh_token", 30 * 24 * 60 * 60))
                // marcador para o proxy.ts do front, com a validade do refresh
                .andExpect(cookie().value("has_session", "1"))
                .andExpect(cookie().path("has_session", "/"))
                .andExpect(cookie().maxAge("has_session", 30 * 24 * 60 * 60));
    }

    @Test
    void emailComMaiusculasTambemEntra() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);

        mockMvc.perform(login("ANA@Pizzaria.com", PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void refreshTokenFicaNoBancoSoComoHash() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);

        String raw = mockMvc.perform(login("ana@pizzaria.com", PASSWORD))
                .andReturn().getResponse().getCookie("refresh_token").getValue();

        assertThat(refreshTokenRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getTokenHash()).isEqualTo(tokenService.sha256(raw)).isNotEqualTo(raw);
            assertThat(saved.isRevoked()).isFalse();
        });
    }

    @Test
    void senhaErradaEEmailInexistenteDaoAMesmaResposta() throws Exception {
        // quem tenta adivinhar não descobre quais e-mails existem
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);

        String wrongPassword = mockMvc.perform(login("ana@pizzaria.com", "errada"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = mockMvc.perform(login("ninguem@pizzaria.com", "errada"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    void emailMalFormatadoTambemDa401() throws Exception {
        mockMvc.perform(login("nao-e-email", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void usuarioInativoNaoEntra() throws Exception {
        User user = activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);
        user.deactivate();
        userRepository.save(user);

        mockMvc.perform(login("ana@pizzaria.com", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void corpoInvalidoVolta400ComErrosPorCampo() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "", "password": "" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void meDevolveOUsuarioDoCookie() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ATTENDANT);
        Cookie access = mockMvc.perform(login("ana@pizzaria.com", PASSWORD))
                .andReturn().getResponse().getCookie("access_token");

        mockMvc.perform(get("/api/me").cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@pizzaria.com"))
                .andExpect(jsonPath("$.role").value("ATTENDANT"));
    }

    @Test
    void meSemCookieVolta401() throws Exception {
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenNoHeaderAuthorizationNaoEAceito() throws Exception {
        // ADR 004: o token só vale vindo do cookie
        User user = activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);

        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenService.createAccessToken(user)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevogaORefreshEApagaOsCookies() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);
        Cookie refresh = mockMvc.perform(login("ana@pizzaria.com", PASSWORD))
                .andReturn().getResponse().getCookie("refresh_token");

        mockMvc.perform(post("/api/auth/logout").with(csrf()).cookie(refresh))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("access_token", 0))
                .andExpect(cookie().maxAge("refresh_token", 0))
                .andExpect(cookie().path("refresh_token", "/api/auth"))
                .andExpect(cookie().maxAge("has_session", 0));

        assertThat(refreshTokenRepository.findAll()).singleElement()
                .satisfies(token -> assertThat(token.isRevoked()).isTrue());
    }

    @Test
    void logoutSemCookieTambemResponde204() throws Exception {
        mockMvc.perform(post("/api/auth/logout").with(csrf())).andExpect(status().isNoContent());
    }
}
