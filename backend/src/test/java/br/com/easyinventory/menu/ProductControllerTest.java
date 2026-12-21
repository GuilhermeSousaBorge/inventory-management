package br.com.easyinventory.menu;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/** /api/products: cardápio com variações e ficha técnica, quem pode editar e o que nunca é apagado. */
@IntegrationTest
@Transactional
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    private Cookie manager;
    private UUID dough;
    private UUID cheese;

    @BeforeEach
    void setUp() {
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER));
        dough = catalog.ingredient("Massa", MeasureUnit.UN).getId();
        cheese = catalog.ingredient("Mussarela", MeasureUnit.KG).getId();
    }

    @Test
    void criaComVariacoesDaMaisBarataParaAMaisCaraEFichaNaMedidaDoIngrediente() throws Exception {
        // a mussarela é controlada em kg; a ficha em 250 g sai como 0,25 kg
        mockMvc.perform(postJson("/api/products", product("Margherita",
                        variant("G", 6990, line(dough, "1", "UN"), line(cheese, "250", "G")),
                        variant("P", 3990, line(dough, "1", "UN"), line(cheese, "100", "G")))).cookie(manager))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.variants[0].name").value("P"))
                .andExpect(jsonPath("$.variants[1].name").value("G"))
                .andExpect(jsonPath("$.variants[1].priceCents").value(6990))
                .andExpect(jsonPath("$.variants[1].recipe[?(@.ingredient.id == '" + cheese + "')].quantity")
                        .value(0.25))
                .andExpect(jsonPath("$.variants[1].recipe[?(@.ingredient.id == '" + cheese + "')].measureUnit")
                        .value("KG"));
    }

    @Test
    void variacaoSemFichaRepetidaOuIngredienteDeOutraGrandezaERecusada() throws Exception {
        mockMvc.perform(postJson("/api/products", product("Calabresa", variant("G", 100))).cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(postJson("/api/products", product("Calabresa",
                        variant("G", 100, line(dough, "1", "UN")), variant("g", 200, line(dough, "1", "UN"))))
                        .cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DUPLICATE_VARIANT"));
        mockMvc.perform(postJson("/api/products", product("Calabresa",
                        variant("G", 100, line(dough, "1", "UN"), line(dough, "2", "UN")))).cookie(manager))
                .andExpect(jsonPath("$.code").value("DUPLICATE_INGREDIENT"));
        mockMvc.perform(postJson("/api/products", product("Calabresa", variant("G", 100, line(cheese, "1", "L"))))
                        .cookie(manager))
                .andExpect(jsonPath("$.code").value("INCOMPATIBLE_UNITS"));
    }

    @Test
    void nomeDeProdutoEUnicoSemDiferenciarMaiusculas() throws Exception {
        create("Portuguesa", variant("Única", 100, line(dough, "1", "UN")));
        mockMvc.perform(postJson("/api/products", product("PORTUGUESA", variant("Única", 100, line(dough, "1", "UN"))))
                        .cookie(manager))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_NAME_TAKEN"));
    }

    @Test
    void variacaoQueSaiDaListaFicaInativaEVoltaComOMesmoId() throws Exception {
        String id = create("Margherita", variant("P", 3990, line(dough, "1", "UN")),
                variant("G", 6990, line(dough, "1", "UN")));
        String body = mockMvc.perform(get("/api/products/" + id).cookie(manager)).andReturn().getResponse()
                .getContentAsString();
        String largeId = JsonPath.read(body, "$.variants[1].id");

        mockMvc.perform(putJson("/api/products/" + id, product("Margherita", variant("P", 3990,
                        line(dough, "1", "UN")))).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(1));

        // pôr o "G" de volta reaproveita a mesma variação (pedidos antigos continuam apontando para ela)
        mockMvc.perform(putJson("/api/products/" + id, product("Margherita",
                        variant("P", 3990, line(dough, "1", "UN")), variant("g", 7490, line(cheese, "300", "G"))))
                        .cookie(manager))
                .andExpect(jsonPath("$.variants[1].id").value(largeId))
                .andExpect(jsonPath("$.variants[1].priceCents").value(7490))
                .andExpect(jsonPath("$.variants[1].recipe.length()").value(1));
    }

    @Test
    void ingredienteDesativadoNaoEntraEmFichaNovaMasPodeFicarNaQueJaTinha() throws Exception {
        String id = create("Margherita", variant("P", 3990, line(dough, "1", "UN")));
        Cookie admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
        mockMvc.perform(postEmpty("/api/ingredients/" + dough + "/deactivate").cookie(admin));

        mockMvc.perform(putJson("/api/products/" + id, product("Margherita", variant("P", 4290,
                        line(dough, "1", "UN")))).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants[0].recipe[0].ingredientActive").value(false));
        mockMvc.perform(postJson("/api/products", product("Calabresa", variant("P", 3990, line(dough, "1", "UN"))))
                        .cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INGREDIENT"));
    }

    @Test
    void atendenteSoConsultaODesativadoSaiDoFiltroDeAtivos() throws Exception {
        String id = create("Margherita", variant("P", 3990, line(dough, "1", "UN")));
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT));

        mockMvc.perform(get("/api/products/" + id).cookie(attendant)).andExpect(status().isOk());
        mockMvc.perform(postJson("/api/products", product("Calabresa", variant("P", 1, line(dough, "1", "UN"))))
                        .cookie(attendant))
                .andExpect(status().isForbidden());
        mockMvc.perform(postEmpty("/api/products/" + id + "/deactivate").cookie(attendant))
                .andExpect(status().isForbidden());

        mockMvc.perform(postEmpty("/api/products/" + id + "/deactivate").cookie(manager))
                .andExpect(jsonPath("$.active").value(false));
        // outros testes commitam produtos "Margherita ...", então a conferência é pelo id
        mockMvc.perform(get("/api/products?active=true&size=100&search=margherita").cookie(attendant))
                .andExpect(jsonPath("$.content[?(@.id == '" + id + "')]").isEmpty());
        mockMvc.perform(get("/api/products?active=false&size=100&search=margherita").cookie(attendant))
                .andExpect(jsonPath("$.content[?(@.id == '" + id + "')]").isNotEmpty());
    }

    private String create(String name, String... variants) throws Exception {
        String body = mockMvc.perform(postJson("/api/products", product(name, variants)).cookie(manager))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    static String product(String name, String... variants) {
        return """
                { "name": "%s", "description": "da casa", "variants": [%s] }
                """.formatted(name, String.join(",", variants));
    }

    static String variant(String name, long priceCents, String... lines) {
        return """
                { "name": "%s", "priceCents": %d, "recipe": [%s] }
                """.formatted(name, priceCents, String.join(",", lines));
    }

    static String line(UUID ingredient, String amount, String unit) {
        return """
                { "ingredientId": "%s", "quantity": { "amount": %s, "unit": "%s" } }
                """.formatted(ingredient, amount, unit);
    }
}
