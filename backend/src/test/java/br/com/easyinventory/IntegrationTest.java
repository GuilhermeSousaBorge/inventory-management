package br.com.easyinventory;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Atalho para teste de integração: app inteira + MockMvc + Postgres do Testcontainers + TestData, CatalogFixtures, MenuFixtures e RecordingChannel (nenhum e-mail sai). */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestData.class, CatalogFixtures.class, MenuFixtures.class,
        RecordingChannel.class})
@ActiveProfiles("test")
public @interface IntegrationTest {
}
