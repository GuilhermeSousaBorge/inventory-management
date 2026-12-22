package br.com.easyinventory.forecast;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static br.com.easyinventory.MenuFixtures.line;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.MenuFixtures;
import br.com.easyinventory.TestData;
import br.com.easyinventory.catalog.Ingredient;
import br.com.easyinventory.catalog.Supplier;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

/**
 * GET /api/units/{id}/purchase-forecast.
 *
 * O sistema não aceita lançamento retroativo, então o teste registra os movimentos pela
 * API e depois muda a data deles direto no banco (moveTo).
 */
@IntegrationTest
@Transactional
class ForecastControllerTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate TODAY = LocalDate.now(ZONE);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Autowired
    private MenuFixtures menu;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    private UUID unit;
    private Cookie manager;
    private Supplier supplier;
    private Ingredient flour;

    @BeforeEach
    void setUp() throws Exception {
        unit = testData.unit("Centro").getId();
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, unit));
        supplier = catalog.supplier("Moinho");
        flour = catalog.ingredient("Farinha", MeasureUnit.KG, supplier);
        count(flour, "100");
    }

    @Test
    void sugereMediaVezesDiasMaisMinimoMenosSaldoMenosPendentes() throws Exception {
        // 28 kg em 28 dias = 1 kg por dia; saldo final 5 kg
        loss(flour, "WASTE", "28", 28);
        count(flour, "5");
        minimum(flour, "3");
        purchase("10", 5000, true);
        count(flour, "5");
        purchase("2", 1000, false);

        // 1 x 14 + 3 - 5 - 2 = 10 kg, a R$ 5,00 o quilo
        forecast(14)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit.id").value(unit.toString()))
                .andExpect(jsonPath("$.days").value(14))
                .andExpect(jsonPath("$.historyFrom").value(TODAY.minusDays(28).toString()))
                .andExpect(jsonPath("$.historyTo").value(TODAY.minusDays(1).toString()))
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].ingredient.id").value(flour.getId().toString()))
                .andExpect(jsonPath("$.lines[0].supplier.id").value(supplier.getId().toString()))
                .andExpect(jsonPath("$.lines[0].measureUnit").value("KG"))
                .andExpect(jsonPath("$.lines[0].historyDays").value(28))
                .andExpect(jsonPath("$.lines[0].dailyAverage").value(1.0))
                .andExpect(jsonPath("$.lines[0].balance").value(5.0))
                .andExpect(jsonPath("$.lines[0].minimumQuantity").value(3.0))
                .andExpect(jsonPath("$.lines[0].pendingQuantity").value(2.0))
                .andExpect(jsonPath("$.lines[0].suggestedQuantity").value(10.0))
                .andExpect(jsonPath("$.lines[0].estimatedCostCents").value(5000));
    }

    @Test
    void contaPedidosMenosEstornosEIgnoraDescarteEHoje() throws Exception {
        UUID pizza = menu.variant("Margherita", 5000, line(flour.getId(), "1000"));
        startOrder(pizza, 14);
        cancel(startOrder(pizza, 9));
        moveAllTo(10);
        loss(flour, "SPOILAGE", "20", 10);
        // hoje ainda não terminou: não entra na média
        loss(flour, "WASTE", "3", 0);

        // só os 14 kg do primeiro pedido, em 10 dias de histórico
        forecast(7)
                .andExpect(jsonPath("$.lines[0].historyDays").value(10))
                .andExpect(jsonPath("$.lines[0].dailyAverage").value(1.4));
    }

    @Test
    void usoAntigoContaComoHistoricoMasNaoEntraNaMedia() throws Exception {
        loss(flour, "WASTE", "50", 60);
        loss(flour, "WASTE", "14", 3);
        forecast(7)
                .andExpect(jsonPath("$.lines[0].historyDays").value(28))
                .andExpect(jsonPath("$.lines[0].dailyAverage").value(0.5))
                .andExpect(jsonPath("$.lines[0].suggestedQuantity").value(0));
    }

    @Test
    void comMenosDeSeteDiasNaoSugere() throws Exception {
        loss(flour, "WASTE", "5", 6);
        forecast(7)
                .andExpect(jsonPath("$.lines[0].historyDays").value(6))
                .andExpect(jsonPath("$.lines[0].dailyAverage").value(nullValue()))
                .andExpect(jsonPath("$.lines[0].suggestedQuantity").value(nullValue()))
                .andExpect(jsonPath("$.lines[0].estimatedCostCents").value(nullValue()));
    }

    @Test
    void saldoNegativoContaComoZeroEFicaMarcado() throws Exception {
        loss(flour, "WASTE", "28", 28);
        count(flour, "1");
        startOrder(menu.variant("Margherita", 5000, line(flour.getId(), "1000")), 3);

        // o pedido de hoje deixa -2 kg; a sugestão é só 1 kg x 7
        forecast(7)
                .andExpect(jsonPath("$.lines[0].balance").value(-2.0))
                .andExpect(jsonPath("$.lines[0].needsAdjustment").value(true))
                .andExpect(jsonPath("$.lines[0].suggestedQuantity").value(7.0));
    }

    @Test
    void fornecedorDesativadoNaoESugeridoEIngredienteDesativadoSai() throws Exception {
        Ingredient old = catalog.ingredient("Aliche", MeasureUnit.KG);
        count(old, "1");
        old.deactivate();
        supplier.deactivate();
        forecast(7)
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].ingredient.id").value(flour.getId().toString()))
                .andExpect(jsonPath("$.lines[0].supplier").value(nullValue()));
    }

    @Test
    void consumoDeOutraUnidadeNaoEntra() throws Exception {
        UUID north = testData.unit("Norte").getId();
        Cookie admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
        loss(flour, "WASTE", "28", 28);
        mockMvc.perform(get(path(north)).cookie(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(0));
    }

    @Test
    void acessoEDiasInvalidos() throws Exception {
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));
        mockMvc.perform(get(path(unit)).cookie(attendant)).andExpect(status().isForbidden());
        mockMvc.perform(get(path(testData.unit("Norte").getId())).cookie(manager)).andExpect(status().isNotFound());
        forecast(0).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_FORECAST_DAYS"));
        forecast(61).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_FORECAST_DAYS"));
    }

    // ---------- apoio ----------

    private static String path(UUID unitId) {
        return "/api/units/" + unitId + "/purchase-forecast";
    }

    private ResultActions forecast(int days) throws Exception {
        // grava o que está só na memória do Hibernate e o faz reler do banco
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(get(path(unit)).param("days", String.valueOf(days)).cookie(manager));
    }

    /** Ajuste para uma contagem em kg (não conta como uso). */
    private void count(Ingredient ingredient, String kilos) throws Exception {
        mockMvc.perform(postJson("/api/units/" + unit + "/movements/adjustments", """
                { "ingredientId": "%s", "countedQuantity": { "amount": %s, "unit": "KG" }, "reason": "contagem" }
                """.formatted(ingredient.getId(), kilos)).cookie(manager)).andExpect(status().isCreated());
    }

    private void loss(Ingredient ingredient, String type, String kilos, int daysAgo) throws Exception {
        String body = mockMvc.perform(postJson("/api/units/" + unit + "/movements/losses", """
                { "ingredientId": "%s", "type": "%s", "quantity": { "amount": %s, "unit": "KG" } }
                """.formatted(ingredient.getId(), type, kilos)).cookie(manager))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        entityManager.flush();
        jdbc.update("update stock_movements set created_at = ? where id = ?::uuid", at(daysAgo),
                JsonPath.<String>read(body, "$.id"));
    }

    /** Muda a data de tudo o que veio de pedidos. */
    private void moveAllTo(int daysAgo) {
        entityManager.flush();
        jdbc.update("update stock_movements set created_at = ? where order_id is not null and unit_id = ?",
                at(daysAgo), unit);
    }

    private static Timestamp at(int daysAgo) {
        return Timestamp.from(TODAY.minusDays(daysAgo).atTime(0, 30).atZone(ZONE).toInstant());
    }

    private void minimum(Ingredient ingredient, String kilos) throws Exception {
        mockMvc.perform(putJson("/api/units/" + unit + "/stock/" + ingredient.getId() + "/minimum", """
                { "minimum": { "amount": %s, "unit": "KG" } }
                """.formatted(kilos)).cookie(manager)).andExpect(status().isOk());
    }

    private void purchase(String kilos, long cents, boolean receive) throws Exception {
        String body = mockMvc.perform(postJson("/api/purchases", """
                { "unitId": "%s", "supplierId": "%s", "items": [
                  { "ingredientId": "%s", "quantity": { "amount": %s, "unit": "KG" }, "totalCents": %d } ] }
                """.formatted(unit, supplier.getId(), flour.getId(), kilos, cents)).cookie(manager))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        if (receive) {
            mockMvc.perform(postEmpty("/api/purchases/" + JsonPath.read(body, "$.id") + "/receive").cookie(manager))
                    .andExpect(status().isOk());
        }
    }

    private String startOrder(UUID variant, int quantity) throws Exception {
        String body = mockMvc.perform(postJson("/api/orders", """
                { "unitId": "%s", "items": [ { "variantId": "%s", "quantity": %d } ] }
                """.formatted(unit, variant, quantity)).cookie(manager))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");
        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(manager)).andExpect(status().isOk());
        return id;
    }

    private void cancel(String orderId) throws Exception {
        mockMvc.perform(postJson("/api/orders/" + orderId + "/cancel", """
                { "reason": "teste", "stock": "RETURN" }
                """).cookie(manager)).andExpect(status().isOk());
    }
}
