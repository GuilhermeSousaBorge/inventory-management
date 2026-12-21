package br.com.easyinventory.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/**
 * Conversão do Page do Spring para o formato de lista da API.
 */
class PageResponseTest {

    @Test
    void copiaOsDadosDaPagina() {
        var page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5);

        PageResponse<String> response = PageResponse.from(page);

        assertThat(response.content()).containsExactly("a", "b");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    @Test
    void converteCadaItemComOMapper() {
        var page = new PageImpl<>(List.of(1, 2), PageRequest.of(0, 20), 2);

        PageResponse<String> response = PageResponse.from(page, n -> "item " + n);

        assertThat(response.content()).containsExactly("item 1", "item 2");
    }
}
