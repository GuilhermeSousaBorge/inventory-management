-- F5: previsão de compras e resumo diário do estoque por e-mail (docs/dominio.md, ADR 015).
-- Mesmas convenções das migrações anteriores.

-- Previsão: "quando este ingrediente foi usado pela primeira vez nesta loja?", para saber
-- quantos dias de histórico existem. Índice parcial só com os movimentos que contam como
-- uso. A ordem (loja, ingrediente, data) deixa o MIN(created_at) sair direto do índice.
CREATE INDEX stock_movements_usage_idx ON stock_movements (unit_id, ingredient_id, created_at)
    WHERE type IN ('ORDER_CONSUMPTION', 'WASTE');

-- Cada pessoa liga ou desliga o resumo em "Minha conta". Começa ligado.
ALTER TABLE users ADD COLUMN stock_summary_enabled BOOLEAN NOT NULL DEFAULT TRUE;

-- O que já foi tratado em cada dia, para o resumo não sair duas vezes (servidor
-- reiniciado, nova tentativa ou dois servidores ao mesmo tempo).
CREATE TABLE stock_summary_deliveries (
    id            UUID         PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES users (id),
    -- dia no fuso da pizzaria
    summary_date  DATE         NOT NULL,
    -- SENDING: reservado, envio em andamento; SENT: enviado; EMPTY: não havia o que avisar;
    -- FAILED: o envio falhou e pode ser tentado de novo
    status        VARCHAR(10)  NOT NULL,
    attempts      INTEGER      NOT NULL DEFAULT 1,
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- é este índice único que garante um resumo por pessoa e dia
    CONSTRAINT stock_summary_deliveries_user_date_uk UNIQUE (user_id, summary_date),
    CONSTRAINT stock_summary_deliveries_status_ck CHECK (status IN ('SENDING', 'SENT', 'EMPTY', 'FAILED'))
);
