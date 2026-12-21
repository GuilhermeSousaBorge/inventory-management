package br.com.easyinventory.auth;

import static br.com.easyinventory.auth.AuthTestSupport.activeUser;
import static br.com.easyinventory.auth.AuthTestSupport.PASSWORD;
import static br.com.easyinventory.auth.AuthTestSupport.rawLogin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.IntegrationTest;
import jakarta.servlet.http.Cookie;

/**
 * CSRF "double submit cookie" (ADR 004): o navegador manda os cookies de auth sozinho,
 * até em requisições disparadas por outro site. O XSRF-TOKEN é legível só pelo nosso JS,
 * que o devolve no header X-XSRF-TOKEN. GET não precisa; POST/PUT/PATCH/DELETE precisam.
 *
 * Aqui não usamos o atalho .with(csrf()). O @DirtiesContext garante um contexto limpo,
 * porque o atalho dos outros testes troca o repositório de CSRF no contexto em cache.
 */
@IntegrationTest
@Transactional
@DirtiesContext(classMode = ClassMode.BEFORE_CLASS)
class CsrfTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void getCsrfEntregaCookieLegivelPeloJavascript() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false))
                .andExpect(cookie().path("XSRF-TOKEN", "/"));
    }

    @Test
    void loginComCookieEHeaderIguaisFunciona() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);
        Cookie xsrf = csrfCookie();

        mockMvc.perform(rawLogin("ana@pizzaria.com", PASSWORD).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk());
    }

    @Test
    void semTokenOuComHeaderErradoVolta403() throws Exception {
        activeUser(userRepository, passwordEncoder, "ana@pizzaria.com", Role.ADMIN);
        Cookie xsrf = csrfCookie();

        mockMvc.perform(rawLogin("ana@pizzaria.com", PASSWORD)).andExpect(status().isForbidden());
        // é o que um site malicioso consegue: o cookie vai, mas ele não sabe o valor do header
        mockMvc.perform(rawLogin("ana@pizzaria.com", PASSWORD).cookie(xsrf)).andExpect(status().isForbidden());
        mockMvc.perform(rawLogin("ana@pizzaria.com", PASSWORD).cookie(xsrf).header("X-XSRF-TOKEN", "inventado"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutERefreshTambemExigemCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/refresh")).andExpect(status().isForbidden());
    }

    private Cookie csrfCookie() throws Exception {
        Cookie xsrf = mockMvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        return xsrf;
    }
}
