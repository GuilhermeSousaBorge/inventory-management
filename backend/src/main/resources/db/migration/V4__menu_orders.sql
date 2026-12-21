-- Fase 3: cardápio (produtos, variações e ficha técnica), pedidos e a baixa automática.
-- Mesmas convenções das migrações anteriores: ids UUID gerados pela aplicação, datas
-- timestamptz, enums como texto com CHECK, quantidades na medida BASE (g, ml, un) com 3
-- casas e dinheiro em centavos (BIGINT).

-- Produto do cardápio (Margherita, Coca-Cola). Preço e ficha ficam na variação (ADR 008).
CREATE TABLE products (
    id           UUID          PRIMARY KEY,
    name         VARCHAR(120)  NOT NULL,
    description  VARCHAR(255),
    active       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX products_name_uk ON products (lower(name));

-- Versão vendável de um produto (P, M, G ou "Única"). Nunca é apagada, porque pedidos
-- antigos apontam para ela: sai do cardápio ficando inativa (ADR 010).
CREATE TABLE product_variants (
    id           UUID          PRIMARY KEY,
    product_id   UUID          NOT NULL REFERENCES products (id),
    name         VARCHAR(40)   NOT NULL,
    -- preço único para todas as unidades (catálogo único), em centavos
    price_cents  BIGINT        NOT NULL,
    active       BOOLEAN       NOT NULL DEFAULT TRUE,

    CONSTRAINT product_variants_price_ck CHECK (price_cents >= 0)
);

-- o nome identifica a variação dentro do produto: tirar o "G" do cardápio e mais tarde
-- colocar de volta reativa a mesma linha (veja Product.replaceVariants)
CREATE UNIQUE INDEX product_variants_product_name_uk ON product_variants (product_id, lower(name));
CREATE INDEX product_variants_product_id_idx ON product_variants (product_id);

-- Ficha técnica: quanto de cada ingrediente uma variação consome. Pode ser apagada e
-- refeita à vontade: a baixa grava o que consumiu em stock_movements, então mudar a ficha
-- não altera pedidos que já foram para o preparo.
CREATE TABLE recipe_items (
    id             UUID          PRIMARY KEY,
    variant_id     UUID          NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    ingredient_id  UUID          NOT NULL REFERENCES ingredients (id),
    quantity       NUMERIC(14,3) NOT NULL,

    CONSTRAINT recipe_items_variant_ingredient_uk UNIQUE (variant_id, ingredient_id),
    CONSTRAINT recipe_items_quantity_ck CHECK (quantity > 0)
);

CREATE INDEX recipe_items_ingredient_id_idx ON recipe_items (ingredient_id);

-- Pedido de um cliente numa unidade.
-- Ciclo: PENDING -> IN_PREPARATION -> COMPLETED; CANCELED a partir de PENDING ou IN_PREPARATION.
CREATE TABLE orders (
    id                   UUID          PRIMARY KEY,
    unit_id              UUID          NOT NULL REFERENCES units (id),
    status               VARCHAR(15)   NOT NULL,
    notes                VARCHAR(500),
    created_by           UUID          NOT NULL REFERENCES users (id),
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- quem mandou para o preparo (é quando o estoque baixa) e quando
    started_by           UUID          REFERENCES users (id),
    started_at           TIMESTAMPTZ,
    -- quem concluiu ou cancelou e quando
    closed_by            UUID          REFERENCES users (id),
    closed_at            TIMESTAMPTZ,
    cancel_reason        VARCHAR(255),
    -- só em pedido cancelado durante o preparo: RETURN (ingredientes voltam) ou DISCARD (viram desperdício)
    canceled_stock       VARCHAR(10),

    CONSTRAINT orders_status_ck CHECK (status IN ('PENDING', 'IN_PREPARATION', 'COMPLETED', 'CANCELED')),
    CONSTRAINT orders_canceled_stock_ck CHECK (canceled_stock IS NULL OR canceled_stock IN ('RETURN', 'DISCARD')),
    -- passou pelo preparo <=> tem quem e quando começou
    CONSTRAINT orders_started_ck CHECK ((started_by IS NULL) = (started_at IS NULL)),
    CONSTRAINT orders_in_preparation_ck CHECK (status <> 'IN_PREPARATION' OR started_at IS NOT NULL),
    -- fechado (concluído ou cancelado) <=> tem quem e quando fechou
    CONSTRAINT orders_closed_ck CHECK (
        (status IN ('PENDING', 'IN_PREPARATION') AND closed_by IS NULL AND closed_at IS NULL)
        OR (status IN ('COMPLETED', 'CANCELED') AND closed_by IS NOT NULL AND closed_at IS NOT NULL)),
    CONSTRAINT orders_completed_ck CHECK (status <> 'COMPLETED' OR started_at IS NOT NULL),
    -- cancelado no preparo precisa de motivo e do destino dos ingredientes; antes do preparo, não tem destino
    CONSTRAINT orders_cancel_ck CHECK (
        (status = 'CANCELED' AND started_at IS NOT NULL AND cancel_reason IS NOT NULL AND canceled_stock IS NOT NULL)
        OR (status = 'CANCELED' AND started_at IS NULL AND canceled_stock IS NULL)
        OR (status <> 'CANCELED' AND cancel_reason IS NULL AND canceled_stock IS NULL))
);

-- a tela de pedidos filtra por unidade e status e ordena pela data
CREATE INDEX orders_unit_status_idx ON orders (unit_id, status, created_at DESC);

-- Itens do pedido. unit_price_cents é o preço da variação no momento da venda: mudar o
-- preço no cardápio depois não muda o total de pedidos antigos.
CREATE TABLE order_items (
    id                UUID     PRIMARY KEY,
    order_id          UUID     NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    variant_id        UUID     NOT NULL REFERENCES product_variants (id),
    quantity          INTEGER  NOT NULL,
    unit_price_cents  BIGINT   NOT NULL,

    CONSTRAINT order_items_order_variant_uk UNIQUE (order_id, variant_id),
    CONSTRAINT order_items_quantity_ck CHECK (quantity > 0),
    CONSTRAINT order_items_price_ck CHECK (unit_price_cents >= 0)
);

CREATE INDEX order_items_variant_id_idx ON order_items (variant_id);

-- ---------- mudanças no estoque (F2) ----------

-- Consumo por pedido pode deixar o saldo negativo (decisão da F3): a pizza está sendo
-- feita, então o mundo real ganha do sistema, e o saldo negativo aparece na tela como
-- "precisa de ajuste". As saídas manuais continuam barradas, agora só pelo Java
-- (StockBalance.withdraw). Por isso esta barreira do banco sai.
ALTER TABLE stock_balances DROP CONSTRAINT stock_balances_quantity_ck;

-- Movimentos ligados a um pedido: a baixa, o estorno e o descarte de um pedido cancelado.
ALTER TABLE stock_movements ADD COLUMN order_id UUID REFERENCES orders (id);
CREATE INDEX stock_movements_order_id_idx ON stock_movements (order_id);

-- novo tipo ORDER_REVERSAL (estorno do cancelamento), que só entra
ALTER TABLE stock_movements DROP CONSTRAINT stock_movements_type_ck;
ALTER TABLE stock_movements ADD CONSTRAINT stock_movements_type_ck CHECK (type IN ('PURCHASE', 'ORDER_CONSUMPTION',
    'ORDER_REVERSAL', 'WASTE', 'SPOILAGE', 'ADJUSTMENT', 'TRANSFER_OUT', 'TRANSFER_IN'));

ALTER TABLE stock_movements DROP CONSTRAINT stock_movements_sign_ck;
ALTER TABLE stock_movements ADD CONSTRAINT stock_movements_sign_ck CHECK (
    type = 'ADJUSTMENT'
    OR (type IN ('PURCHASE', 'TRANSFER_IN', 'ORDER_REVERSAL') AND quantity > 0)
    OR (type IN ('ORDER_CONSUMPTION', 'WASTE', 'SPOILAGE', 'TRANSFER_OUT') AND quantity < 0));

-- baixa e estorno sempre apontam para o pedido; fora eles, só o desperdício de um pedido
-- cancelado (DISCARD) pode apontar para um pedido
ALTER TABLE stock_movements ADD CONSTRAINT stock_movements_order_ck CHECK (
    (type NOT IN ('ORDER_CONSUMPTION', 'ORDER_REVERSAL') OR order_id IS NOT NULL)
    AND (order_id IS NULL OR type IN ('ORDER_CONSUMPTION', 'ORDER_REVERSAL', 'WASTE')));
