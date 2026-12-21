package br.com.easyinventory.shared.domain;

import java.math.BigDecimal;

/**
 * Tabela de conversão das medidas aceitas. Cada medida diz a grandeza dela e quantas
 * unidades da medida base (g, ml ou un) ela vale.
 *
 * Por que um enum e não uma tabela no banco: estes fatores são leis da física e nunca
 * mudam (1 kg é sempre 1000 g). Em código eles ficam versionados, testados e sem uma
 * consulta a mais. Conversões que mudam por produto, como "saco de 25 kg", seriam outra
 * coisa (embalagem) e aí sim iriam para o banco.
 *
 * O nome da constante (KG, G...) é o código que vai para o banco e para a API.
 */
public enum MeasureUnit {

    KG("kg", "Quilograma", Dimension.MASS, "1000"),
    G("g", "Grama", Dimension.MASS, "1"),
    L("L", "Litro", Dimension.VOLUME, "1000"),
    ML("ml", "Mililitro", Dimension.VOLUME, "1"),
    UN("un", "Unidade", Dimension.COUNT, "1");

    private final String symbol;
    private final String label;
    private final Dimension dimension;
    private final BigDecimal factorToBase;

    MeasureUnit(String symbol, String label, Dimension dimension, String factorToBase) {
        this.symbol = symbol;
        this.label = label;
        this.dimension = dimension;
        // String e não double: 0.1 em double não é exatamente 0.1, e estoque não pode acumular erro
        this.factorToBase = new BigDecimal(factorToBase);
    }

    /** A medida em que o banco guarda quantidades desta grandeza. */
    public MeasureUnit base() {
        if (dimension == Dimension.MASS) {
            return G;
        }
        if (dimension == Dimension.VOLUME) {
            return ML;
        }
        return UN;
    }

    public boolean isCompatibleWith(MeasureUnit other) {
        return dimension == other.dimension;
    }

    public String symbol() {
        return symbol;
    }

    public String label() {
        return label;
    }

    public Dimension dimension() {
        return dimension;
    }

    public BigDecimal factorToBase() {
        return factorToBase;
    }
}
