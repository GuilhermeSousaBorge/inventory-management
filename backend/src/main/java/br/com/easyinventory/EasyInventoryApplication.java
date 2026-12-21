package br.com.easyinventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada da API. @SpringBootApplication liga a configuração automática
 * e procura componentes (@Service, @Controller...) neste pacote e nos subpacotes.
 */
@SpringBootApplication
public class EasyInventoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(EasyInventoryApplication.class, args);
    }
}
