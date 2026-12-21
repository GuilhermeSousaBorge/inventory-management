package br.com.easyinventory.catalog;

import static br.com.easyinventory.catalog.CatalogTestSupport.postEmpty;
import static br.com.easyinventory.catalog.CatalogTestSupport.postJson;
import static br.com.easyinventory.catalog.CatalogTestSupport.putJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/** /api/categories: admin e gerente escrevem, atendente só lê. */
@IntegrationTest
@Transactional
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    private Cookie manager;
    private Cookie attendant;

    @BeforeEach
    void setUp() {
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER));
        attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT));
    }

    @Test
    void gerenteCriaEditaEDesativa() throws Exception {
        String body = mockMvc.perform(postJson("/api/categories", """
                        { "name": "Laticínios", "description": "Queijos e cremes" }
                        """).cookie(manager))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Laticínios"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        mockMvc.perform(putJson("/api/categories/" + id, """
                        { "name": "Laticínios e frios" }
                        """).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").doesNotExist());
        mockMvc.perform(postEmpty("/api/categories/" + id + "/deactivate").cookie(manager))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void nomeRepetidoDa409() throws Exception {
        mockMvc.perform(postJson("/api/categories", "{ \"name\": \"Bebidas\" }").cookie(manager));

        mockMvc.perform(postJson("/api/categories", "{ \"name\": \" bebidas \" }").cookie(manager))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_NAME_TAKEN"));
    }

    @Test
    void atendenteLeMasNaoEscreve() throws Exception {
        mockMvc.perform(postJson("/api/categories", "{ \"name\": \"Bebidas\" }").cookie(manager));

        mockMvc.perform(get("/api/categories?search=beb").cookie(attendant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(postJson("/api/categories", "{ \"name\": \"Molhos\" }").cookie(attendant))
                .andExpect(status().isForbidden());
    }

    @Test
    void semSessaoDa401() throws Exception {
        mockMvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
    }
}
