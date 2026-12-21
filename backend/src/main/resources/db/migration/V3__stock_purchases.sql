-- Fase 2: saldos por unidade, movimentações de estoque e compras.
-- Mesmas convenções da V1 e V2: ids UUID gerados pela aplicação, datas timestamptz,
-- enums como texto com CHECK. Quantidades sempre na medida BASE da grandeza (g, ml, un),
-- com 3 casas decimais (ADR 011): 25 kg viram 25000.000.

-- Saldo de um ingrediente numa unidade. Nasce na primeira movimentação ou quando alguém
-- define o estoque mínimo; antes disso o saldo é zero e a tela mostra zero.
CREATE TABLE stock_balances (
    id                UUID          PRIMARY KEY,
    unit_id           UUID          NOT NULL REFERENCES units (id),
    ingredient_id     UUID          NOT NULL REFERENCES ingredients (id),
    quantity          NUMERIC(14,3) NOT NULL DEFAULT 0,
    -- NULL = a unidade não definiu mínimo para este ingrediente (não entra no alerta)
    minimum_quantity  NUMERIC(14,3),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),

    -- um saldo por ingrediente e unidade; é este índice que barra a criação em dobro
    CONSTRAINT stock_balances_unit_ingredient_uk UNIQUE (unit_id, ingredient_id),
    -- última barreira: mesmo que um bug no service deixe passar, o banco não aceita saldo negativo
    CONSTRAINT stock_balances_quantity_ck CHECK (quantity >= 0),
    CONSTRAINT stock_balances_minimum_ck CHECK (minimum_quantity IS NULL OR minimum_quantity >= 0)
);

CREATE INDEX stock_balances_ingredient_id_idx ON stock_balances (ingredient_id);

-- Compra a um fornecedor, para uma unidade. Ciclo: PENDING -> RECEIVED ou CANCELED.
CREATE TABLE purchases (
    id            UUID         PRIMARY KEY,
    unit_id       UUID         NOT NULL REFERENCES units (id),
    supplier_id   UUID         NOT NULL REFERENCES suppliers (id),
    status        VARCHAR(10)  NOT NULL,
    notes         VARCHAR(500),
    created_by    UUID         NOT NULL REFERENCES users (id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- quem fechou a compra (recebeu ou cancelou) e quando; NULL enquanto PENDING
    closed_by     UUID         REFERENCES users (id),
    closed_at     TIMESTAMPTZ,

    CONSTRAINT purchases_status_ck CHECK (status IN ('PENDING', 'RECEIVED', 'CANCELED')),
    -- compra fechada sempre diz quem fechou e quando; pendente nunca
    CONSTRAINT purchases_closed_ck CHECK (
        (status = 'PENDING' AND closed_by IS NULL AND closed_at IS NULL)
        OR (status <> 'PENDING' AND closed_by IS NOT NULL AND closed_at IS NOT NULL))
);

-- a lista de compras filtra por unidade e status e ordena pela data
CREATE INDEX purchases_unit_status_idx ON purchases (unit_id, status, created_at DESC);
CREATE INDEX purchases_supplier_id_idx ON purchases (supplier_id);

-- Itens da compra. Preço é o total do item em centavos (o que está na nota), não o preço
-- por kg: evita arredondar preço unitário e bate com o valor pago.
CREATE TABLE purchase_items (
    id             UUID          PRIMARY KEY,
    purchase_id    UUID          NOT NULL REFERENCES purchases (id) ON DELETE CASCADE,
    ingredient_id  UUID          NOT NULL REFERENCES ingredients (id),
    quantity       NUMERIC(14,3) NOT NULL,
    total_cents    BIGINT        NOT NULL,

    -- o mesmo ingrediente duas vezes na compra vira uma linha só (soma na tela)
    CONSTRAINT purchase_items_purchase_ingredient_uk UNIQUE (purchase_id, ingredient_id),
    CONSTRAINT purchase_items_quantity_ck CHECK (quantity > 0),
    CONSTRAINT purchase_items_total_ck CHECK (total_cents >= 0)
);

CREATE INDEX purchase_items_ingredient_id_idx ON purchase_items (ingredient_id);

-- Toda entrada ou saída de estoque. Nunca é editada nem apagada: é o histórico.
CREATE TABLE stock_movements (
    id                   UUID          PRIMARY KEY,
    unit_id              UUID          NOT NULL REFERENCES units (id),
    ingredient_id        UUID          NOT NULL REFERENCES ingredients (id),
    type                 VARCHAR(20)   NOT NULL,
    -- com sinal: positivo entra, negativo sai. Assim o saldo é a soma dos movimentos.
    quantity             NUMERIC(14,3) NOT NULL,
    -- saldo logo depois deste movimento; o histórico mostra a evolução sem recalcular
    balance_after        NUMERIC(14,3) NOT NULL,
    reason               VARCHAR(255),
    created_by           UUID          NOT NULL REFERENCES users (id),
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- origem do movimento, quando houver: a compra recebida ou a transferência
    purchase_id          UUID          REFERENCES purchases (id),
    -- mesmo valor nos dois movimentos de uma transferência (TRANSFER_OUT e TRANSFER_IN)
    transfer_id          UUID,
    -- a outra loja da transferência: destino no OUT, origem no IN
    counterpart_unit_id  UUID          REFERENCES units (id),

    CONSTRAINT stock_movements_type_ck CHECK (type IN ('PURCHASE', 'ORDER_CONSUMPTION', 'WASTE', 'SPOILAGE',
        'ADJUSTMENT', 'TRANSFER_OUT', 'TRANSFER_IN')),
    CONSTRAINT stock_movements_quantity_ck CHECK (quantity <> 0),
    -- o sinal tem de bater com o tipo; ADJUSTMENT pode ser dos dois jeitos
    CONSTRAINT stock_movements_sign_ck CHECK (
        type = 'ADJUSTMENT'
        OR (type IN ('PURCHASE', 'TRANSFER_IN') AND quantity > 0)
        OR (type IN ('ORDER_CONSUMPTION', 'WASTE', 'SPOILAGE', 'TRANSFER_OUT') AND quantity < 0)),
    CONSTRAINT stock_movements_adjustment_reason_ck CHECK (type <> 'ADJUSTMENT' OR reason IS NOT NULL),
    CONSTRAINT stock_movements_purchase_ck CHECK ((type = 'PURCHASE') = (purchase_id IS NOT NULL)),
    CONSTRAINT stock_movements_transfer_ck CHECK (
        (type IN ('TRANSFER_OUT', 'TRANSFER_IN')) = (transfer_id IS NOT NULL AND counterpart_unit_id IS NOT NULL))
);

-- o histórico de uma unidade é sempre lido do mais novo para o mais antigo
CREATE INDEX stock_movements_unit_created_idx ON stock_movements (unit_id, created_at DESC);
CREATE INDEX stock_movements_ingredient_id_idx ON stock_movements (ingredient_id);
CREATE INDEX stock_movements_purchase_id_idx ON stock_movements (purchase_id);
CREATE INDEX stock_movements_transfer_id_idx ON stock_movements (transfer_id);
