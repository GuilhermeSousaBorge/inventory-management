package br.com.easyinventory.stock;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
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

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/** /api/units/{unitId}/movements: perdas, ajustes, transferências e o histórico. */
@IntegrationTest
@Transactional
class MovementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    private UUID unit;
    private Cookie manager;
    private Cookie admin;
    private UUID cheese;

    @BeforeEach
    void setUp() throws Exception {
        unit = testData.unit("Centro").getId();
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, unit));
        admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
        cheese = catalog.ingredient("Mussarela", MeasureUnit.KG).getId();
        count(unit, cheese, "10", "KG").andExpect(status().isCreated());
    }

    @Test
    void ajusteGravaADiferencaDaContagem() throws Exception {
        // sistema tem 10 kg, contaram 9,5 kg: sai 0,5 kg
        count(unit, cheese, "9500", "G")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.quantity").value(-0.5))
                .andExpect(jsonPath("$.balanceAfter").value(9.5))
                .andExpect(jsonPath("$.measureUnit").value("KG"))
                .andExpect(jsonPath("$.reason").value("contagem"))
                .andExpect(jsonPath("$.createdBy.name").value("Ana Souza"));
    }

    @Test
    void ajusteSemMotivoOuSemDiferencaERecusado() throws Exception {
        mockMvc.perform(postJson(movements(unit) + "/adjustments", """
                        { "ingredientId": "%s", "countedQuantity": { "amount": 3, "unit": "KG" }, "reason": " " }
                        """.formatted(cheese)).cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        count(unit, cheese, "10", "KG")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("NOTHING_TO_ADJUST"));
    }

    @Test
    void perdaTiraDoSaldoMasNuncaDeixaNegativo() throws Exception {
        loss("WASTE", "2", "KG", manager)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("WASTE"))
                .andExpect(jsonPath("$.quantity").value(-2))
                .andExpect(jsonPath("$.balanceAfter").value(8));
        loss("SPOILAGE", "8001", "G", manager)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                // a mensagem vem na medida do ingrediente, e não em gramas
                .andExpect(jsonPath("$.detail").value("Saldo insuficiente: há 8 kg e a saída pede 8,001 kg"));
        loss("SPOILAGE", "8", "KG", manager)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balanceAfter").value(0));
    }

    @Test
    void perdaRecusaTipoQuantidadeEMedidaInvalidos() throws Exception {
        loss("PURCHASE", "1", "KG", manager)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MOVEMENT_TYPE"));
        loss("WASTE", "0", "KG", manager)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_QUANTITY"));
        loss("WASTE", "1", "L", manager)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INCOMPATIBLE_UNITS"));
    }

    @Test
    void atendenteNaoRegistraMovimentos() throws Exception {
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));

        loss("WASTE", "1", "KG", attendant).andExpect(status().isForbidden());
        mockMvc.perform(get(movements(unit)).cookie(attendant)).andExpect(status().isOk());
    }

    @Test
    void transferenciaGravaDoisMovimentosLigados() throws Exception {
        // o gerente não trabalha no destino, e mesmo assim pode enviar para lá
        UUID destination = testData.unit("Bairro").getId();

        transfer(destination, "4", manager)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TRANSFER_OUT"))
                .andExpect(jsonPath("$.quantity").value(-4))
                .andExpect(jsonPath("$.balanceAfter").value(6))
                .andExpect(jsonPath("$.counterpartUnit.id").value(destination.toString()));

        mockMvc.perform(get(movements(destination)).cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("TRANSFER_IN"))
                .andExpect(jsonPath("$.content[0].quantity").value(4))
                .andExpect(jsonPath("$.content[0].counterpartUnit.id").value(unit.toString()));
        mockMvc.perform(get("/api/units/" + destination + "/stock?size=100").cookie(admin))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + cheese + "')].quantity").value(4.0));
    }

    @Test
    void gerenteVeTodosOsDestinosAtivosMasAtendenteNao() throws Exception {
        UUID other = testData.unit("Bairro").getId();
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));

        mockMvc.perform(get("/api/units/transfer-destinations").cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '" + other + "')].name").exists());
        mockMvc.perform(get("/api/units/transfer-destinations").cookie(attendant))
                .andExpect(status().isForbidden());
    }

    @Test
    void transferenciaRecusaMesmaUnidadeDestinoInativoESaldoInsuficiente() throws Exception {
        transfer(unit, "1", manager)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAME_UNIT_TRANSFER"));

        UUID closed = testData.unit("Fechada").getId();
        mockMvc.perform(postEmpty("/api/units/" + closed + "/deactivate").cookie(admin));
        transfer(closed, "1", manager)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UNIT"));

        transfer(testData.unit("Bairro").getId(), "11", manager)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test
    void historicoDoMaisNovoParaOMaisAntigoEFiltraPorTipo() throws Exception {
        loss("WASTE", "1", "KG", manager);

        mockMvc.perform(get(movements(unit)).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("WASTE"))
                .andExpect(jsonPath("$.content[1].type").value("ADJUSTMENT"));
        mockMvc.perform(get(movements(unit) + "?type=ADJUSTMENT").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get(movements(unit) + "?from=2000-01-01T00:00:00Z&to=2000-01-02T00:00:00Z").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private ResultActions count(UUID unitId, UUID ingredient, String amount, String measure) throws Exception {
        return mockMvc.perform(postJson(movements(unitId) + "/adjustments", """
                { "ingredientId": "%s", "countedQuantity": { "amount": %s, "unit": "%s" }, "reason": "contagem" }
                """.formatted(ingredient, amount, measure)).cookie(manager));
    }

    private ResultActions loss(String type, String amount, String measure, Cookie who) throws Exception {
        return mockMvc.perform(postJson(movements(unit) + "/losses", """
                { "ingredientId": "%s", "type": "%s", "quantity": { "amount": %s, "unit": "%s" } }
                """.formatted(cheese, type, amount, measure)).cookie(who));
    }

    private ResultActions transfer(UUID destination, String kg, Cookie who) throws Exception {
        return mockMvc.perform(postJson(movements(unit) + "/transfers", """
                { "ingredientId": "%s", "destinationUnitId": "%s", "quantity": { "amount": %s, "unit": "KG" } }
                """.formatted(cheese, destination, kg)).cookie(who));
    }

    private static String movements(UUID unitId) {
        return "/api/units/" + unitId + "/movements";
    }
}
