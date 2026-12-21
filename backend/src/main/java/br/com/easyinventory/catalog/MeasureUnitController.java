package br.com.easyinventory.catalog;

import java.util.Arrays;
import java.util.List;

import br.com.easyinventory.shared.domain.MeasureUnit;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Publica a tabela de conversão (MeasureUnit) para o front montar o seletor de medida
 * e converter quantidades na tela com os mesmos fatores do backend.
 *
 * É uma lista fixa e pequena, então sai como array e não como PageResponse: é a única
 * exceção à regra de listas paginadas, registrada aqui para não virar precedente.
 */
@RestController
@RequestMapping("/api/measure-units")
public class MeasureUnitController {

    @GetMapping
    public List<MeasureUnitResponse> list() {
        return Arrays.stream(MeasureUnit.values())
                .map(MeasureUnitResponse::from)
                .toList();
    }
}
