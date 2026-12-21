package br.com.easyinventory;

import org.junit.jupiter.api.Test;

/**
 * Teste mais básico: a aplicação sobe, as migrações rodam e as entidades batem com as tabelas.
 */
@IntegrationTest
class EasyInventoryApplicationTests {

    @Test
    void contextoSobeComAsMigracoes() {
        // sobe a aplicação inteira e roda o Flyway; o ddl-auto=validate confere entidades x tabelas
    }
}
