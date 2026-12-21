package br.com.easyinventory.orders;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static br.com.easyinventory.MenuFixtures.line;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import br.com.easyinventory.MenuFixtures;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/**
 * /api/orders: ciclo do pedido, baixa pela ficha técnica no preparo, estorno ou descarte
 * no cancelamento, saldo negativo só pelo consumo e escopo por unidade.
 *
 * Estoque inicial em todo teste: 1000 g de farinha e 500 g de mussarela.
 * Pizza: 300 g de farinha + 200 g de mussarela, R$ 50,00.
 */
@IntegrationTest
@Transactional
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Autowired
    private MenuFixtures menu;

    private UUID unit;
    private Cookie attendant;
    private Cookie manager;
    private UUID flour;
    private UUID cheese;
    private UUID pizza;

    @BeforeEach
    void setUp() throws Exception {
        unit = testData.unit("Centro").getId();
        attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, unit));
        flour = catalog.ingredient("Farinha", MeasureUnit.G).getId();
        cheese = catalog.ingredient("Mussarela", MeasureUnit.G).getId();
        pizza = menu.variant("Margherita", 5000, line(flour, "300"), line(cheese, "200"));
        count(flour, "1000");
        count(cheese, "500");
    }

    @Test
    void criaPendenteComPrecoDoCardapioSemMexerNoEstoque() throws Exception {
        mockMvc.perform(postJson("/api/orders", order(unit, item(pizza, 2))).cookie(attendant))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalCents").value(10000))
                .andExpect(jsonPath("$.items[0].unitPriceCents").value(5000))
                .andExpect(jsonPath("$.items[0].variantName").value("Única"))
                .andExpect(jsonPath("$.startedBy").doesNotExist());
        mockMvc.perform(get(movements() + "?type=ORDER_CONSUMPTION").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void prepararDaBaixaPelaFichaSomandoOIngredienteDeItensDiferentes() throws Exception {
        UUID calzone = menu.variant("Calzone", 4500, line(flour, "250"));
        String id = create(item(pizza, 2), item(calzone, 1));

        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(attendant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PREPARATION"))
                .andExpect(jsonPath("$.startedBy.name").value("Ana Souza"));

        // farinha: 2 x 300 + 250 = 850 g num movimento só; mussarela: 2 x 200 = 400 g
        mockMvc.perform(get(movements() + "?type=ORDER_CONSUMPTION&orderId=" + id).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + flour + "')].quantity").value(-850.0))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + cheese + "')].quantity").value(-400.0))
                .andExpect(jsonPath("$.content[0].orderId").value(id));
        balance(flour).andExpect(jsonPath("$.content[0].quantity").value(150.0));
    }

    @Test
    void prepararDuasVezesOuConcluirPendenteERecusado() throws Exception {
        String id = create(item(pizza, 1));
        mockMvc.perform(postEmpty("/api/orders/" + id + "/complete").cookie(attendant))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_ORDER_STATUS"));

        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(attendant)).andExpect(status().isOk());
        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(attendant))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_ORDER_STATUS"));
        mockMvc.perform(putJson("/api/orders/" + id, update(item(pizza, 3))).cookie(attendant))
                .andExpect(jsonPath("$.code").value("INVALID_ORDER_STATUS"));
        balance(flour).andExpect(jsonPath("$.content[0].quantity").value(700.0));
    }

    @Test
    void consumoPodeDeixarSaldoNegativoMasSaidaManualNao() throws Exception {
        // 3 pizzas pedem 600 g de mussarela; há 500 g
        start(create(item(pizza, 3)));

        balance(cheese)
                .andExpect(jsonPath("$.content[0].quantity").value(-100.0))
                .andExpect(jsonPath("$.content[0].needsAdjustment").value(true));
        mockMvc.perform(postJson(movements() + "/losses", """
                        { "ingredientId": "%s", "type": "WASTE", "quantity": { "amount": 1, "unit": "G" } }
                        """.formatted(cheese)).cookie(manager))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));

        // entrada sempre passa, mesmo que o saldo continue negativo depois dela
        String purchase = JsonPath.read(mockMvc.perform(postJson("/api/purchases", """
                        { "unitId": "%s", "supplierId": "%s", "items": [
                          { "ingredientId": "%s", "quantity": { "amount": 50, "unit": "G" }, "totalCents": 100 } ] }
                        """.formatted(unit, catalog.supplier("Atacadão").getId(), cheese)).cookie(manager))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(postEmpty("/api/purchases/" + purchase + "/receive").cookie(manager))
                .andExpect(status().isOk());
        balance(cheese).andExpect(jsonPath("$.content[0].quantity").value(-50.0));

        // a contagem física acerta o saldo
        count(cheese, "0");
        balance(cheese).andExpect(jsonPath("$.content[0].needsAdjustment").value(false));
    }

    @Test
    void cancelarEmPreparoExigeMotivoEDevolveOQueSaiu() throws Exception {
        String id = create(item(pizza, 2));
        start(id);

        cancel(id, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REASON"));
        cancel(id, """
                { "reason": "cliente desistiu" }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.canceledStock").value("RETURN"))
                .andExpect(jsonPath("$.cancelReason").value("cliente desistiu"));

        mockMvc.perform(get(movements() + "?type=ORDER_REVERSAL&orderId=" + id).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + flour + "')].quantity").value(600.0))
                .andExpect(jsonPath("$.content[0].reason").value("cliente desistiu"));
        balance(flour).andExpect(jsonPath("$.content[0].quantity").value(1000.0));
        balance(cheese).andExpect(jsonPath("$.content[0].quantity").value(500.0));
    }

    @Test
    void cancelarEmPreparoComDescarteNaoDevolveEContaComoDesperdicio() throws Exception {
        String id = create(item(pizza, 1));
        start(id);

        cancel(id, """
                { "reason": "pizza queimou", "stock": "DISCARD" }
                """)
                .andExpect(jsonPath("$.canceledStock").value("DISCARD"));

        // o saldo continua o de depois do preparo: a comida foi para o lixo
        balance(flour).andExpect(jsonPath("$.content[0].quantity").value(700.0));
        mockMvc.perform(get(movements() + "?type=WASTE&orderId=" + id).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + flour + "')].quantity").value(-300.0));
        mockMvc.perform(get(movements() + "?orderId=" + id).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void estornoDevolveOQueFoiBaixadoMesmoQueAFichaTenhaMudado() throws Exception {
        String product = JsonPath.read(mockMvc.perform(postJson("/api/products", productJson("Calabresa", "300"))
                .cookie(manager)).andReturn().getResponse().getContentAsString(), "$.id");
        String variant = JsonPath.read(mockMvc.perform(get("/api/products/" + product).cookie(manager))
                .andReturn().getResponse().getContentAsString(), "$.variants[0].id");
        String id = create(item(UUID.fromString(variant), 1));
        start(id);

        // a ficha passa a pedir 500 g, mas o pedido baixou 300 g: o estorno devolve 300 g
        mockMvc.perform(putJson("/api/products/" + product, productJson("Calabresa", "500")).cookie(manager))
                .andExpect(status().isOk());
        cancel(id, """
                { "reason": "cliente desistiu" }
                """).andExpect(status().isOk());

        balance(flour).andExpect(jsonPath("$.content[0].quantity").value(1000.0));
    }

    @Test
    void cancelarPendenteNaoMexeNoEstoqueEConcluidoNaoCancela() throws Exception {
        String pending = create(item(pizza, 1));
        cancel(pending, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.canceledStock").doesNotExist());

        String done = create(item(pizza, 1));
        start(done);
        mockMvc.perform(postEmpty("/api/orders/" + done + "/complete").cookie(attendant))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.closedBy.name").value("Ana Souza"));
        cancel(done, """
                { "reason": "tarde demais" }
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_ORDER_STATUS"));

        mockMvc.perform(get(movements() + "?type=ORDER_REVERSAL").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void itemMantemOPrecoComQueEntrouEForaDoCardapioNaoEntraEmPedidoNovo() throws Exception {
        String product = JsonPath.read(mockMvc.perform(postJson("/api/products", productJson("Calabresa", "300"))
                .cookie(manager)).andReturn().getResponse().getContentAsString(), "$.id");
        UUID calabresa = UUID.fromString(JsonPath.read(mockMvc.perform(get("/api/products/" + product)
                .cookie(manager)).andReturn().getResponse().getContentAsString(), "$.variants[0].id"));
        String id = create(item(calabresa, 1));

        // preço sobe de R$ 45 para R$ 55 e o produto sai do cardápio
        mockMvc.perform(putJson("/api/products/" + product, productJson("Calabresa", "300")
                .replace("4500", "5500")).cookie(manager)).andExpect(status().isOk());
        mockMvc.perform(postEmpty("/api/products/" + product + "/deactivate").cookie(manager));

        // o item que já estava no pedido fica, com o preço antigo; só a quantidade muda
        mockMvc.perform(putJson("/api/orders/" + id, update(item(calabresa, 2))).cookie(attendant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCents").value(9000));
        mockMvc.perform(postJson("/api/orders", order(unit, item(calabresa, 1))).cookie(attendant))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VARIANT"));
    }

    @Test
    void quemNaoTrabalhaNaUnidadeNaoVeNemMexeNoPedido() throws Exception {
        String id = create(item(pizza, 1));
        Cookie otherAttendant = testData.sessionOf(testData.user("outro@pizzaria.com", Role.ATTENDANT));

        mockMvc.perform(get("/api/orders/" + id).cookie(otherAttendant))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(otherAttendant))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/orders").cookie(otherAttendant))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(postJson("/api/orders", order(unit, item(pizza, 1))).cookie(otherAttendant))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/orders?status=PENDING&unitId=" + unit).cookie(attendant))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ---------- apoio ----------

    private String create(String... items) throws Exception {
        String body = mockMvc.perform(postJson("/api/orders", order(unit, items)).cookie(attendant))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void start(String id) throws Exception {
        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(attendant)).andExpect(status().isOk());
    }

    private ResultActions cancel(String id, String body) throws Exception {
        return mockMvc.perform(postJson("/api/orders/" + id + "/cancel", body).cookie(attendant));
    }

    private void count(UUID ingredient, String grams) throws Exception {
        mockMvc.perform(postJson(movements() + "/adjustments", """
                { "ingredientId": "%s", "countedQuantity": { "amount": %s, "unit": "G" }, "reason": "contagem" }
                """.formatted(ingredient, grams)).cookie(manager));
    }

    private ResultActions balance(UUID ingredient) throws Exception {
        String name = JsonPath.read(mockMvc.perform(get("/api/ingredients/" + ingredient).cookie(manager))
                .andReturn().getResponse().getContentAsString(), "$.name");
        return mockMvc.perform(get("/api/units/" + unit + "/stock").param("search", name).cookie(manager));
    }

    private String movements() {
        return "/api/units/" + unit + "/movements";
    }

    /** Produto pela API (para o teste poder editar a ficha e o preço depois). */
    private String productJson(String name, String flourGrams) {
        return """
                { "name": "%s", "variants": [ { "name": "Única", "priceCents": 4500, "recipe": [
                  { "ingredientId": "%s", "quantity": { "amount": %s, "unit": "G" } } ] } ] }
                """.formatted(name, flour, flourGrams);
    }

    private static String order(UUID unitId, String... items) {
        return """
                { "unitId": "%s", "notes": "sem cebola", "items": [%s] }
                """.formatted(unitId, String.join(",", items));
    }

    private static String update(String... items) {
        return """
                { "items": [%s] }
                """.formatted(String.join(",", items));
    }

    private static String item(UUID variant, int quantity) {
        return """
                { "variantId": "%s", "quantity": %d }
                """.formatted(variant, quantity);
    }
}
