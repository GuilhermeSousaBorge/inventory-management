package br.com.easyinventory.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Separado do SecurityConfig para que testes de fatia (@DataJpaTest), que não sobem
 * a parte web, consigam usar o PasswordEncoder.
 */
@Configuration
public class PasswordConfig {

    /** Delegating: hoje bcrypt, e o prefixo {bcrypt} permite trocar o algoritmo depois. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
