-- Fase 0: autenticação (módulo auth).
-- Convenções: ids UUID gerados pela aplicação; datas com fuso (timestamptz);
-- enums como texto com CHECK; nomes de constraint <tabela>_<coluna>_<tipo>.

CREATE TABLE users (
    id             UUID         PRIMARY KEY,
    name           VARCHAR(120) NOT NULL,
    email          VARCHAR(254) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT users_role_ck   CHECK (role IN ('ADMIN', 'MANAGER', 'ATTENDANT')),
    CONSTRAINT users_status_ck CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- e-mail único sem diferenciar maiúsculas (o tipo Email já normaliza; isto é a garantia do banco)
CREATE UNIQUE INDEX users_email_uk ON users (lower(email));

-- Refresh token opaco e rotativo: só o hash SHA-256 (hex) fica no banco.
-- Todos os tokens de uma mesma sessão compartilham family_id; reuso revoga a família.
CREATE TABLE refresh_tokens (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  CHAR(64)    NOT NULL,
    family_id   UUID        NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT refresh_tokens_token_hash_uk UNIQUE (token_hash)
);

CREATE INDEX refresh_tokens_user_id_idx   ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family_id_idx ON refresh_tokens (family_id);
