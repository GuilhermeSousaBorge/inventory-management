package br.com.easyinventory.units;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/** Rotas de /api/units: escrita só do admin e leitura limitada ao vínculo. */
@IntegrationTest
@Transactional
class UnitControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    private Cookie admin;

    @BeforeEach
    void setUp() {
        // Sem apagar as unidades dos outros testes: os testes de concorrência commitam
        // unidades com saldo e pedidos, e a chave estrangeira não deixaria. Quem precisa
        // contar unidades usa um prefixo próprio na busca (veja adminListaTodasEFiltraPorSituacao).
        admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
    }

    @Test
    void adminCriaEditaDesativaEReativa() throws Exception {
        String id = JsonPath.read(mockMvc.perform(create("Centro", "Rua A, 10").cookie(admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Centro"))
                .andExpect(jsonPath("$.address").value("Rua A, 10"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(put("/api/units/" + id).with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "  Centro Histórico ", "address": "" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Centro Histórico"))
                .andExpect(jsonPath("$.address").doesNotExist());

        mockMvc.perform(post("/api/units/" + id + "/deactivate").with(csrf()).cookie(admin))
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post("/api/units/" + id + "/activate").with(csrf()).cookie(admin))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void nomeRepetidoSemDiferenciarMaiusculasDa409() throws Exception {
        mockMvc.perform(create("Centro", null).cookie(admin)).andExpect(status().isCreated());

        mockMvc.perform(create("CENTRO", null).cookie(admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UNIT_NAME_TAKEN"));
    }

    @Test
    void nomeVazioDa400ComErroNoCampo() throws Exception {
        mockMvc.perform(create("", null).cookie(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void gerenteNaoCriaUnidade() throws Exception {
        Cookie manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER));

        mockMvc.perform(create("Centro", null).cookie(manager))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminListaTodasEFiltraPorSituacao() throws Exception {
        testData.unit("Listagem Centro");
        Unit closed = testData.unit("Listagem Bairro");
        closed.deactivate();

        mockMvc.perform(get("/api/units?search=listagem").cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/units?active=false&search=listagem").cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].active").value(false));
        mockMvc.perform(get("/api/units").param("search", "listagem cent").cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void atendenteSoEnxergaAsUnidadesAtivasDele() throws Exception {
        Unit mine = testData.unit("Centro");
        Unit mineClosed = testData.unit("Antiga");
        Unit other = testData.unit("Bairro");
        mineClosed.deactivate();
        Cookie attendant = testData.sessionOf(
                testData.user("caixa@pizzaria.com", Role.ATTENDANT, mine.getId(), mineClosed.getId()));

        mockMvc.perform(get("/api/units?active=false").cookie(attendant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(mine.getId().toString()));
        mockMvc.perform(get("/api/units/" + mine.getId()).cookie(attendant)).andExpect(status().isOk());
        // unidade dos outros responde 404, não 403: não revela que o id existe
        mockMvc.perform(get("/api/units/" + other.getId()).cookie(attendant))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("UNIT_NOT_FOUND"));
    }

    @Test
    void ordenacaoPorCampoInexistenteDa400() throws Exception {
        mockMvc.perform(get("/api/units?sort=senha").cookie(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void tamanhoDePaginaTemTeto() throws Exception {
        mockMvc.perform(get("/api/units?size=5000").cookie(admin))
                .andExpect(jsonPath("$.size").value(100));
    }

    private MockHttpServletRequestBuilder create(String name, String address) {
        String addressJson = address == null ? "null" : "\"" + address + "\"";
        return post("/api/units").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "name": "%s", "address": %s }
                        """.formatted(name, addressJson));
    }
}
