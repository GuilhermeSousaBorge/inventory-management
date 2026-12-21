package br.com.easyinventory.stock;

/**
 * Tipos de movimentação (docs/dominio.md, "Tipos de movimentação"). O nome da constante
 * é o código que vai para o banco e para a API; o rótulo em português fica na tela.
 *
 * Cada tipo sabe a direção que pode ter. O banco confere a mesma regra
 * (stock_movements_sign_ck), para um bug aqui não gravar uma compra que tira estoque.
 */
public enum MovementType {

    /** Recebimento de uma compra. */
    PURCHASE(Direction.IN),
    /** Baixa automática pela ficha técnica, quando o pedido vai para o preparo. */
    ORDER_CONSUMPTION(Direction.OUT),
    /**
     * Estorno: o pedido em preparo foi cancelado e os ingredientes voltaram. É um
     * movimento novo, e não uma marcação na baixa original, porque o histórico nunca é
     * editado (ADR 013).
     */
    ORDER_REVERSAL(Direction.IN),
    /** Perda no preparo: pizza refeita, massa queimada, ingrediente derrubado. */
    WASTE(Direction.OUT),
    /** Descarte por estar vencido ou estragado. */
    SPOILAGE(Direction.OUT),
    /** Contagem física diferente do sistema; motivo obrigatório. */
    ADJUSTMENT(Direction.BOTH),
    /** Envio para outra unidade. */
    TRANSFER_OUT(Direction.OUT),
    /** Recebimento de outra unidade. */
    TRANSFER_IN(Direction.IN);

    private final Direction direction;

    MovementType(Direction direction) {
        this.direction = direction;
    }

    /** Confere se uma quantidade com sinal combina com o tipo: compra só entra, perda só sai. */
    boolean accepts(int signum) {
        if (signum == 0) {
            return false;
        }
        if (direction == Direction.BOTH) {
            return true;
        }
        return (direction == Direction.IN) == (signum > 0);
    }

    /** Perdas que a pessoa registra à mão. As outras saídas têm rota própria. */
    boolean isLoss() {
        return this == WASTE || this == SPOILAGE;
    }

    private enum Direction {
        IN, OUT, BOTH
    }
}
