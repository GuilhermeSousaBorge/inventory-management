package br.com.easyinventory.audit;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.users.User;
import jakarta.servlet.http.Cookie;

/**
 * /api/audit e a gravação por evento: quem fez, o que mudou (antes e depois), gravado na
 * mesma transação da ação, e só o admin consulta.
 */
@IntegrationTest
@Transactional
class AuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    private User owner;
    private Cookie admin;
    /** Nomes de categoria são únicos no banco; o sufixo evita bater com dados de outros testes. */
    private final String suffix = UUID.randomUUID().toString().substring(0, 6);

    @BeforeEach
    void setUp() {
        owner = testData.admin("dono@pizzaria.com");
        admin = testData.sessionOf(owner);
    }

    @Test
    void criacaoEEdicaoGuardamQuemFezEOQueMudou() throws Exception {
        String id = createCategory("Laticínios " + suffix);
        mockMvc.perform(putJson("/api/categories/" + id, """
                { "name": "Frios %s", "description": "queijos e embutidos" }
                """.formatted(suffix)).cookie(admin)).andExpect(status().isOk());

        history("CATEGORY", id)
                .andExpect(jsonPath("$.totalElements").value(2))
                // mais novo primeiro
                .andExpect(jsonPath("$.content[0].action").value("UPDATED"))
                .andExpect(jsonPath("$.content[0].label").value("Frios " + suffix))
                .andExpect(jsonPath("$.content[0].user.id").value(owner.getId().toString()))
                .andExpect(jsonPath("$.content[0].changes.name.before").value("Laticínios " + suffix))
                .andExpect(jsonPath("$.content[0].changes.name.after").value("Frios " + suffix))
                .andExpect(jsonPath("$.content[0].changes.description.after").value("queijos e embutidos"))
                // o que não mudou não aparece
                .andExpect(jsonPath("$.content[0].changes.active").doesNotExist())
                .andExpect(jsonPath("$.content[1].action").value("CREATED"))
                .andExpect(jsonPath("$.content[1].changes.name.before").isEmpty())
                .andExpect(jsonPath("$.content[1].changes.name.after").value("Laticínios " + suffix));
    }

    @Test
    void operacaoRecusadaNaoDeixaRegistro() throws Exception {
        String id = createCategory("Laticínios " + suffix);
        createCategory("Frios " + suffix);
        mockMvc.perform(putJson("/api/categories/" + id, """
                { "name": "Frios %s" }
                """.formatted(suffix)).cookie(admin)).andExpect(status().isConflict());

        history("CATEGORY", id)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("CREATED"));
    }

    @Test
    void desativarRegistraSoOFato() throws Exception {
        String id = createCategory("Bebidas " + suffix);
        mockMvc.perform(postEmpty("/api/categories/" + id + "/deactivate").cookie(admin))
                .andExpect(status().isOk());

        history("CATEGORY", id)
                .andExpect(jsonPath("$.content[0].action").value("DEACTIVATED"))
                .andExpect(jsonPath("$.content[0].changes").isEmpty());
    }

    @Test
    void senhaRedefinidaNaoVaiParaAAuditoria() throws Exception {
        User attendant = testData.user("caixa@pizzaria.com", Role.ATTENDANT);
        mockMvc.perform(putJson("/api/users/" + attendant.getId() + "/password", """
                { "password": "nova-senha-secreta" }
                """).cookie(admin)).andExpect(status().isNoContent());

        history("USER", attendant.getId().toString())
                .andExpect(jsonPath("$.content[0].action").value("PASSWORD_RESET"))
                .andExpect(jsonPath("$.content[0].changes").isEmpty())
                .andExpect(content().string(not(containsString("nova-senha-secreta"))));
    }

    @Test
    void loginCertoEErradoSaoRegistrados() throws Exception {
        User manager = testData.user("gerente@pizzaria.com", Role.MANAGER);
        login("gerente@pizzaria.com", "senha-errada").andExpect(status().isUnauthorized());
        login("gerente@pizzaria.com", TestData.PASSWORD).andExpect(status().isOk());

        mockMvc.perform(get("/api/audit").param("entityType", "SESSION").param("userId", manager.getId().toString())
                .cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("LOGIN_SUCCEEDED"));
        mockMvc.perform(get("/api/audit").param("action", "LOGIN_FAILED").cookie(admin))
                .andExpect(jsonPath("$.content[0].label").value("gerente@pizzaria.com"))
                .andExpect(jsonPath("$.content[0].user").doesNotExist())
                .andExpect(content().string(not(containsString("senha-errada"))));
    }

    @Test
    void estoqueMinimoGuardaAUnidadeEOValorNaMedidaDoIngrediente() throws Exception {
        UUID unit = testData.unit("Centro").getId();
        UUID flour = catalog.ingredient("Farinha", MeasureUnit.KG).getId();
        mockMvc.perform(putJson("/api/units/" + unit + "/stock/" + flour + "/minimum", """
                { "minimum": { "amount": 5000, "unit": "G" } }
                """).cookie(admin)).andExpect(status().isOk());

        history("STOCK_MINIMUM", flour.toString())
                .andExpect(jsonPath("$.content[0].action").value("MINIMUM_CHANGED"))
                .andExpect(jsonPath("$.content[0].unit.id").value(unit.toString()))
                .andExpect(jsonPath("$.content[0].changes.minimum.before").isEmpty())
                .andExpect(jsonPath("$.content[0].changes.minimum.after").value("5 kg"));
    }

    @Test
    void compraRecebidaFicaRegistradaComAUnidade() throws Exception {
        UUID unit = testData.unit("Centro").getId();
        UUID supplier = catalog.supplier("Moinho").getId();
        UUID flour = catalog.ingredient("Farinha", MeasureUnit.KG).getId();
        String body = mockMvc.perform(postJson("/api/purchases", """
                { "unitId": "%s", "supplierId": "%s", "items": [
                  { "ingredientId": "%s", "quantity": { "amount": 10, "unit": "KG" }, "totalCents": 30000 } ] }
                """.formatted(unit, supplier, flour)).cookie(admin))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");
        mockMvc.perform(postEmpty("/api/purchases/" + id + "/receive").cookie(admin)).andExpect(status().isOk());

        history("PURCHASE", id)
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].action").value("RECEIVED"))
                .andExpect(jsonPath("$.content[0].label").value("Moinho, R$ 300,00"))
                .andExpect(jsonPath("$.content[0].unit.id").value(unit.toString()));
    }

    @Test
    void soOAdminConsulta() throws Exception {
        Cookie manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER));
        mockMvc.perform(get("/api/audit").cookie(manager)).andExpect(status().isForbidden());
    }

    // ---------- apoio ----------

    private String createCategory(String name) throws Exception {
        String body = mockMvc.perform(postJson("/api/categories", """
                { "name": "%s" }
                """.formatted(name)).cookie(admin))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions history(String entityType, String id) throws Exception {
        return mockMvc.perform(get("/api/audit").param("entityType", entityType).param("entityId", id)
                .cookie(admin)).andExpect(status().isOk());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(postJson("/api/auth/login", """
                { "email": "%s", "password": "%s" }
                """.formatted(email, password)));
    }
}
