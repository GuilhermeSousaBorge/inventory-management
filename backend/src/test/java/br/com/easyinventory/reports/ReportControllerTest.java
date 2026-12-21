package br.com.easyinventory.reports;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.MenuFixtures.line;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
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
 * /api/reports: consumo, perdas e vendas, com custo médio ponderado das compras.
 *
 * Compras recebidas de farinha: 10 kg por R$ 300,00 e 1 kg por R$ 50,00. Custo médio:
 * 35000 centavos / 11000 g. A mussarela nunca foi comprada (sem custo).
 * Pizza: 300 g de farinha + 200 g de mussarela, R$ 50,00.
 */
@IntegrationTest
@Transactional
class ReportControllerTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Autowired
    private MenuFixtures menu;

    private UUID unit;
    private Cookie manager;
    private Cookie attendant;
    private UUID flour;
    private UUID cheese;
    private UUID pizza;

    @BeforeEach
    void setUp() throws Exception {
        unit = testData.unit("Centro").getId();
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, unit));
        attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));
        flour = catalog.ingredient("Farinha", MeasureUnit.G).getId();
        cheese = catalog.ingredient("Mussarela", MeasureUnit.G).getId();
        pizza = menu.variant("Margherita", 5000, line(flour, "300"), line(cheese, "200"));
        UUID supplier = catalog.supplier("Moinho").getId();
        receive(supplier, "10", 30000);
        receive(supplier, "1", 5000);
    }

    @Test
    void consumoDescontaEstornoECalculaCustoMedio() throws Exception {
        complete(order(2));
        cancel(start(order(1)), "RETURN");
        cancel(order(1), null);

        report("consumption")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(TODAY.toString()))
                .andExpect(jsonPath("$.unit.id").value(unit.toString()))
                .andExpect(jsonPath("$.lines.length()").value(2))
                // mais caro primeiro; sem custo por último
                .andExpect(jsonPath("$.lines[0].ingredient.id").value(flour.toString()))
                .andExpect(jsonPath("$.lines[0].quantity").value(600.0))
                // 35000 x 600 / 11000 = 1909,09 -> 1909
                .andExpect(jsonPath("$.lines[0].costCents").value(1909))
                .andExpect(jsonPath("$.lines[1].ingredient.id").value(cheese.toString()))
                .andExpect(jsonPath("$.lines[1].quantity").value(400.0))
                .andExpect(jsonPath("$.lines[1].costCents").doesNotExist())
                .andExpect(jsonPath("$.totalCostCents").value(1909))
                .andExpect(jsonPath("$.missingCost").value(true));
    }

    @Test
    void perdasSeparamDesperdicioDeDescarteEIncluemPedidoDescartado() throws Exception {
        loss("WASTE", "100");
        loss("SPOILAGE", "50");
        cancel(start(order(1)), "DISCARD");

        report("losses")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].ingredient.id").value(flour.toString()))
                // 100 g perdidos + 300 g do pedido descartado
                .andExpect(jsonPath("$.lines[0].wasteQuantity").value(400.0))
                .andExpect(jsonPath("$.lines[0].spoilageQuantity").value(50.0))
                .andExpect(jsonPath("$.lines[0].wasteCostCents").value(1273))
                .andExpect(jsonPath("$.lines[0].spoilageCostCents").value(159))
                .andExpect(jsonPath("$.lines[1].wasteQuantity").value(200.0))
                .andExpect(jsonPath("$.lines[1].spoilageQuantity").value(0))
                .andExpect(jsonPath("$.lines[1].wasteCostCents").doesNotExist())
                .andExpect(jsonPath("$.lines[1].spoilageCostCents").value(0))
                .andExpect(jsonPath("$.wasteCostCents").value(1273))
                .andExpect(jsonPath("$.spoilageCostCents").value(159))
                .andExpect(jsonPath("$.missingCost").value(true));
    }

    @Test
    void vendasContamSoPedidosConcluidos() throws Exception {
        complete(order(2));
        complete(order(1));
        cancel(start(order(3)), "RETURN");
        order(5);

        report("sales")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedOrders").value(2))
                .andExpect(jsonPath("$.revenueCents").value(15000))
                .andExpect(jsonPath("$.averageTicketCents").value(7500))
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].variantId").value(pizza.toString()))
                .andExpect(jsonPath("$.lines[0].variantName").value("Única"))
                .andExpect(jsonPath("$.lines[0].quantity").value(3))
                .andExpect(jsonPath("$.lines[0].revenueCents").value(15000));
    }

    @Test
    void semUnidadeSomaAsUnidadesDoGerente() throws Exception {
        complete(order(1));
        mockMvc.perform(get("/api/reports/sales").cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit").doesNotExist())
                .andExpect(jsonPath("$.to").value(TODAY.toString()))
                .andExpect(jsonPath("$.from").value(TODAY.minusDays(29).toString()))
                .andExpect(jsonPath("$.completedOrders").value(1));
    }

    @Test
    void periodoForaDoIntervaloNaoTemMovimentos() throws Exception {
        complete(order(1));
        mockMvc.perform(get("/api/reports/consumption").cookie(manager)
                .param("from", TODAY.minusDays(10).toString()).param("to", TODAY.minusDays(1).toString()))
                .andExpect(jsonPath("$.lines.length()").value(0))
                .andExpect(jsonPath("$.totalCostCents").value(0))
                .andExpect(jsonPath("$.missingCost").value(false));
    }

    @Test
    void periodoInvalidoResponde400() throws Exception {
        mockMvc.perform(get("/api/reports/sales").cookie(manager)
                .param("from", TODAY.toString()).param("to", TODAY.minusDays(1).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        mockMvc.perform(get("/api/reports/sales").cookie(manager)
                .param("from", TODAY.minusDays(366).toString()).param("to", TODAY.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
    }

    @Test
    void atendenteNaoVeRelatorios() throws Exception {
        mockMvc.perform(get("/api/reports/sales").cookie(attendant)).andExpect(status().isForbidden());
    }

    @Test
    void gerenteNaoVeUnidadeAlheia() throws Exception {
        UUID other = testData.unit("Norte").getId();
        mockMvc.perform(get("/api/reports/losses").param("unitId", other.toString()).cookie(manager))
                .andExpect(status().isNotFound());
    }

    // ---------- apoio ----------

    private ResultActions report(String name) throws Exception {
        return mockMvc.perform(get("/api/reports/" + name).cookie(manager).param("unitId", unit.toString())
                .param("from", TODAY.toString()).param("to", TODAY.toString()));
    }

    private void receive(UUID supplier, String kilos, long cents) throws Exception {
        String body = mockMvc.perform(postJson("/api/purchases", """
                { "unitId": "%s", "supplierId": "%s", "items": [
                  { "ingredientId": "%s", "quantity": { "amount": %s, "unit": "KG" }, "totalCents": %d } ] }
                """.formatted(unit, supplier, flour, kilos, cents)).cookie(manager))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(postEmpty("/api/purchases/" + JsonPath.read(body, "$.id") + "/receive").cookie(manager))
                .andExpect(status().isOk());
    }

    private String order(int pizzas) throws Exception {
        String body = mockMvc.perform(postJson("/api/orders", """
                { "unitId": "%s", "items": [ { "variantId": "%s", "quantity": %d } ] }
                """.formatted(unit, pizza, pizzas)).cookie(attendant))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String start(String id) throws Exception {
        mockMvc.perform(postEmpty("/api/orders/" + id + "/start").cookie(attendant)).andExpect(status().isOk());
        return id;
    }

    private void complete(String id) throws Exception {
        start(id);
        mockMvc.perform(postEmpty("/api/orders/" + id + "/complete").cookie(attendant)).andExpect(status().isOk());
    }

    /** stock null: cancelamento antes do preparo (não mexe no estoque). */
    private void cancel(String id, String stock) throws Exception {
        String body = stock == null ? "{}" : """
                { "reason": "teste", "stock": "%s" }
                """.formatted(stock);
        mockMvc.perform(postJson("/api/orders/" + id + "/cancel", body).cookie(attendant)).andExpect(status().isOk());
    }

    private void loss(String type, String grams) throws Exception {
        mockMvc.perform(postJson("/api/units/" + unit + "/movements/losses", """
                { "ingredientId": "%s", "type": "%s", "quantity": { "amount": %s, "unit": "G" } }
                """.formatted(flour, type, grams)).cookie(manager)).andExpect(status().isCreated());
    }
}
