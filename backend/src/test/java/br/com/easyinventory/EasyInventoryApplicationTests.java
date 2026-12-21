package br.com.easyinventory;

import org.junit.jupiter.api.Test;

@IntegrationTest
class EasyInventoryApplicationTests {

    @Test
    void contextoSobeComAsMigracoes() {
        // sobe a aplicação inteira e roda o Flyway; o ddl-auto=validate confere entidades x tabelas
    }
}
