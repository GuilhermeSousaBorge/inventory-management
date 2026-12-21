package br.com.easyinventory.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchPatternTest {

    @Test
    void vazioAchaTudo() {
        assertThat(SearchPattern.contains(null)).isEqualTo("%");
        assertThat(SearchPattern.contains("  ")).isEqualTo("%");
    }

    @Test
    void minusculasSemEspacosNasPontas() {
        assertThat(SearchPattern.contains("  Mussa ")).isEqualTo("%mussa%");
    }

    @Test
    void curingasDoLikeViramTextoComum() {
        assertThat(SearchPattern.contains("50%_off")).isEqualTo("%50\\%\\_off%");
    }
}
