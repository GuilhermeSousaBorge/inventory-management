package br.com.easyinventory.users;

import static br.com.easyinventory.users.UserManagementTest.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.auth.RefreshTokenRepository;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/**
 * ADR 009: perfil e situação do usuário são lidos do banco a cada requisição, e as
 * sessões são revogadas quando o acesso muda. Um access token ainda dentro da validade
 * para de funcionar na hora.
 */
@IntegrationTest
@Transactional
class AccessRevocationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    private Cookie admin;
    private User bia;

    @BeforeEach
    void setUp() {
        admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
        bia = testData.user("bia@pizzaria.com", Role.MANAGER);
    }

    @Test
    void desativarCortaOAccessTokenEORefreshNaHora() throws Exception {
        MockHttpServletResponse session = loginAsBia();
        Cookie access = session.getCookie("access_token");
        mockMvc.perform(get("/api/me").cookie(access)).andExpect(status().isOk());

        mockMvc.perform(post("/api/users/" + bia.getId() + "/deactivate").with(csrf()).cookie(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/me").cookie(access)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/refresh").with(csrf()).cookie(session.getCookie("refresh_token")))
                .andExpect(status().isUnauthorized());
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedAtIsNull(bia.getId())).isEmpty();
    }

    @Test
    void reativarDeixaEntrarDeNovo() throws Exception {
        mockMvc.perform(post("/api/users/" + bia.getId() + "/deactivate").with(csrf()).cookie(admin));
        mockMvc.perform(login("bia@pizzaria.com", TestData.PASSWORD)).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/users/" + bia.getId() + "/activate").with(csrf()).cookie(admin))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(login("bia@pizzaria.com", TestData.PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void mudarOPerfilValeNaProximaRequisicao() throws Exception {
        MockHttpServletResponse session = loginAsBia();
        Cookie access = session.getCookie("access_token");
        mockMvc.perform(newCategory("Laticínios").cookie(access)).andExpect(status().isCreated());

        mockMvc.perform(put("/api/users/" + bia.getId()).with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Bia", "email": "bia@pizzaria.com", "role": "ATTENDANT",
                                  "unitIds": ["%s"] }
                                """.formatted(bia.getUnitIds().iterator().next())))
                .andExpect(status().isOk());

        // mesmo cookie, ainda dentro dos 15 min: agora é atendente e não cadastra
        mockMvc.perform(newCategory("Embalagens").cookie(access)).andExpect(status().isForbidden());
        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedAtIsNull(bia.getId())).isEmpty();
    }

    @Test
    void adminRedefineSenhaEAsSessoesAntigasCaem() throws Exception {
        loginAsBia();

        mockMvc.perform(put("/api/users/" + bia.getId() + "/password").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "password": "senha-nova-456" }
                                """))
                .andExpect(status().isNoContent());

        assertThat(refreshTokenRepository.findAllByUserIdAndRevokedAtIsNull(bia.getId())).isEmpty();
        mockMvc.perform(login("bia@pizzaria.com", TestData.PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(login("bia@pizzaria.com", "senha-nova-456")).andExpect(status().isOk());
    }

    @Test
    void usuarioTrocaAPropriaSenhaInformandoAAtual() throws Exception {
        Cookie access = testData.sessionOf(bia);

        mockMvc.perform(changeOwnPassword("errada", "senha-nova-456").cookie(access))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
        mockMvc.perform(changeOwnPassword(TestData.PASSWORD, "senha-nova-456").cookie(access))
                .andExpect(status().isNoContent());

        mockMvc.perform(login("bia@pizzaria.com", "senha-nova-456")).andExpect(status().isOk());
    }

    private MockHttpServletResponse loginAsBia() throws Exception {
        return mockMvc.perform(login("bia@pizzaria.com", TestData.PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder newCategory(String name) {
        return post("/api/categories").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "name": "%s" }
                        """.formatted(name));
    }

    private MockHttpServletRequestBuilder changeOwnPassword(
            String current, String next) {
        return put("/api/me/password").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "currentPassword": "%s", "newPassword": "%s" }
                        """.formatted(current, next));
    }
}
