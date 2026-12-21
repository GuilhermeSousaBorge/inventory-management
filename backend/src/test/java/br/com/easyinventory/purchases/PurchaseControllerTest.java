package br.com.easyinventory.purchases;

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

/** /api/purchases: ciclo PENDING -> RECEIVED | CANCELED, entrada no estoque e escopo por unidade. */
@IntegrationTest
@Transactional
class PurchaseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    private UUID unit;
    private Cookie manager;
    private UUID supplier;
    private UUID flour;
    private UUID cheese;

    @BeforeEach
    void setUp() {
        unit = testData.unit("Centro").getId();
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, unit));
        supplier = catalog.supplier("Atacadão").getId();
        flour = catalog.ingredient("Farinha", MeasureUnit.KG).getId();
        cheese = catalog.ingredient("Mussarela", MeasureUnit.G).getId();
    }

    @Test
    void criaPendenteComTotalEQuantidadeNaMedidaDoIngrediente() throws Exception {
        // mussarela é controlada em g; comprar 2 kg sai como 2000 g
        mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier,
                        item(flour, "25", "KG", 11250), item(cheese, "2", "KG", 9000))).cookie(manager))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalCents").value(20250))
                .andExpect(jsonPath("$.supplier.name").value("Atacadão"))
                .andExpect(jsonPath("$.createdBy.name").value("Ana Souza"))
                .andExpect(jsonPath("$.closedBy").doesNotExist())
                .andExpect(jsonPath("$.items[?(@.ingredient.id == '" + cheese + "')].quantity").value(2000.0));
    }

    @Test
    void receberDaEntradaNoEstoqueUmaVezSo() throws Exception {
        String id = create(item(flour, "25", "KG", 11250));

        mockMvc.perform(postEmpty("/api/purchases/" + id + "/receive").cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.closedBy.name").value("Ana Souza"));
        mockMvc.perform(get("/api/units/" + unit + "/movements?type=PURCHASE").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].quantity").value(25))
                .andExpect(jsonPath("$.content[0].purchaseId").value(id));

        mockMvc.perform(postEmpty("/api/purchases/" + id + "/receive").cookie(manager))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PURCHASE_NOT_PENDING"));
        mockMvc.perform(get("/api/units/" + unit + "/stock?size=100").cookie(manager))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + flour + "')].quantity").value(25.0));
    }

    @Test
    void cancelarNaoMexeNoEstoqueENaoDeixaEditar() throws Exception {
        String id = create(item(flour, "25", "KG", 11250));

        mockMvc.perform(postEmpty("/api/purchases/" + id + "/cancel").cookie(manager))
                .andExpect(jsonPath("$.status").value("CANCELED"));
        mockMvc.perform(get("/api/units/" + unit + "/movements").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(putJson("/api/purchases/" + id, update(supplier, item(flour, "1", "KG", 100)))
                        .cookie(manager))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PURCHASE_NOT_PENDING"));
    }

    @Test
    void editarTrocaItensMantendoOsQueContinuam() throws Exception {
        String id = create(item(flour, "25", "KG", 11250));

        // a farinha continua (com outra quantidade) e a mussarela entra
        mockMvc.perform(putJson("/api/purchases/" + id,
                        update(supplier, item(flour, "50", "KG", 22500), item(cheese, "1000", "G", 4500)))
                        .cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalCents").value(27000));
        mockMvc.perform(putJson("/api/purchases/" + id, update(supplier, item(cheese, "500", "G", 2250)))
                        .cookie(manager))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalCents").value(2250));
    }

    @Test
    void itensRepetidosVaziosOuDeOutraGrandezaSaoRecusados() throws Exception {
        mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier,
                        item(flour, "1", "KG", 100), item(flour, "2", "KG", 200))).cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DUPLICATE_INGREDIENT"));
        mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier)).cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier, item(flour, "1", "L", 100)))
                        .cookie(manager))
                .andExpect(jsonPath("$.code").value("INCOMPATIBLE_UNITS"));
    }

    @Test
    void fornecedorDesativadoNaoEntraEmCompraNova() throws Exception {
        Cookie admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
        mockMvc.perform(postEmpty("/api/suppliers/" + supplier + "/deactivate").cookie(admin));

        mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier, item(flour, "1", "KG", 100)))
                        .cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SUPPLIER"));
    }

    @Test
    void atendenteNaoVeComprasEGerenteSoVeAsDaSuaUnidade() throws Exception {
        String id = create(item(flour, "1", "KG", 100));
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));
        Cookie otherManager = testData.sessionOf(testData.user("outro@pizzaria.com", Role.MANAGER));

        mockMvc.perform(get("/api/purchases").cookie(attendant)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/purchases/" + id).cookie(otherManager))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PURCHASE_NOT_FOUND"));
        mockMvc.perform(postEmpty("/api/purchases/" + id + "/receive").cookie(otherManager))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/purchases").cookie(otherManager))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/purchases?status=PENDING&unitId=" + unit).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier, item(flour, "1", "KG", 100)))
                        .cookie(otherManager))
                .andExpect(status().isNotFound());
    }

    private String create(String... items) throws Exception {
        String body = mockMvc.perform(postJson("/api/purchases", purchase(unit, supplier, items)).cookie(manager))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static String purchase(UUID unitId, UUID supplierId, String... items) {
        return """
                { "unitId": "%s", "supplierId": "%s", "items": [%s] }
                """.formatted(unitId, supplierId, String.join(",", items));
    }

    private static String update(UUID supplierId, String... items) {
        return """
                { "supplierId": "%s", "notes": "entregar cedo", "items": [%s] }
                """.formatted(supplierId, String.join(",", items));
    }

    private static String item(UUID ingredient, String amount, String unit, long cents) {
        return """
                { "ingredientId": "%s", "quantity": { "amount": %s, "unit": "%s" }, "totalCents": %d }
                """.formatted(ingredient, amount, unit, cents);
    }
}
