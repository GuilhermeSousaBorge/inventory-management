-- Fase 1: unidades, vínculo de usuários a unidades e catálogo (categorias, fornecedores, ingredientes).
-- Mesmas convenções da V1. Nada é apagado: cadastros são desativados (coluna active), porque
-- as movimentações da F2 vão apontar para eles e o histórico não pode quebrar.

CREATE TABLE units (
    id          UUID         PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    address     VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- nome único sem diferenciar maiúsculas: "Centro" e "centro" seriam a mesma loja
CREATE UNIQUE INDEX units_name_uk ON units (lower(name));

-- Vínculo N:N. Gerente e atendente têm uma ou mais unidades; o admin não tem nenhuma (vê todas).
-- ON DELETE CASCADE só por segurança: usuário e unidade são desativados, não apagados.
CREATE TABLE user_units (
    user_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    unit_id  UUID NOT NULL REFERENCES units (id) ON DELETE CASCADE,

    CONSTRAINT user_units_pk PRIMARY KEY (user_id, unit_id)
);

-- a PK já indexa (user_id, unit_id); este índice atende "quem trabalha na unidade X"
CREATE INDEX user_units_unit_id_idx ON user_units (unit_id);

CREATE TABLE categories (
    id           UUID         PRIMARY KEY,
    name         VARCHAR(80)  NOT NULL,
    description  VARCHAR(255),
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX categories_name_uk ON categories (lower(name));

CREATE TABLE suppliers (
    id            UUID         PRIMARY KEY,
    name          VARCHAR(150) NOT NULL,
    -- sem pontuação, 14 caracteres (aceita o CNPJ alfanumérico); opcional, mas único quando existe
    cnpj          VARCHAR(14),
    contact_name  VARCHAR(120),
    phone         VARCHAR(20),
    email         VARCHAR(254),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- UNIQUE no Postgres aceita vários NULL, então fornecedor sem CNPJ não conflita
    CONSTRAINT suppliers_cnpj_uk UNIQUE (cnpj)
);

CREATE TABLE ingredients (
    id                   UUID         PRIMARY KEY,
    name                 VARCHAR(120) NOT NULL,
    description          VARCHAR(255),
    category_id          UUID         NOT NULL REFERENCES categories (id),
    -- medida em que o ingrediente aparece na tela; o estoque (F2) grava na base da grandeza
    measure_unit         VARCHAR(5)   NOT NULL,
    default_supplier_id  UUID         REFERENCES suppliers (id),
    active               BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ingredients_measure_unit_ck CHECK (measure_unit IN ('KG', 'G', 'L', 'ML', 'UN'))
);

CREATE UNIQUE INDEX ingredients_name_uk ON ingredients (lower(name));
-- o Postgres não indexa chave estrangeira sozinho; sem isto, filtrar por categoria lê a tabela toda
CREATE INDEX ingredients_category_id_idx ON ingredients (category_id);
CREATE INDEX ingredients_default_supplier_id_idx ON ingredients (default_supplier_id);
