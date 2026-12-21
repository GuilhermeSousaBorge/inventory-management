-- F4: auditoria e índices dos relatórios (docs/dominio.md, ADR 014).
-- Mesmas convenções das migrações anteriores: ids UUID gerados pela aplicação,
-- timestamptz, enums como texto com CHECK.

-- Auditoria: quem fez o quê, em qual registro e quando. Só recebe INSERT; nada aqui é
-- editado nem apagado.
CREATE TABLE audit_log (
    id           UUID          PRIMARY KEY,
    occurred_at  TIMESTAMPTZ   NOT NULL,
    -- quem fez; NULL só num login recusado. Com FK: usuário nunca é apagado (ADR 010)
    user_id      UUID          REFERENCES users (id),
    action       VARCHAR(20)   NOT NULL,
    entity_type  VARCHAR(20)   NOT NULL,
    -- sem FK de propósito: aponta para tabelas diferentes conforme entity_type
    entity_id    UUID,
    unit_id      UUID          REFERENCES units (id),
    -- nome do registro no momento da ação ("Mussarela"), ou o e-mail digitado no login
    label        VARCHAR(255),
    -- {"campo": {"before": ..., "after": ...}}; jsonb permite consultar dentro, se um dia precisar
    changes      JSONB         NOT NULL DEFAULT '{}',

    CONSTRAINT audit_log_action_ck CHECK (action IN ('CREATED', 'UPDATED', 'DEACTIVATED', 'ACTIVATED',
        'PASSWORD_RESET', 'PASSWORD_CHANGED', 'RECEIVED', 'CANCELED', 'MINIMUM_CHANGED', 'LOGIN_SUCCEEDED',
        'LOGIN_FAILED')),
    CONSTRAINT audit_log_entity_type_ck CHECK (entity_type IN ('UNIT', 'USER', 'CATEGORY', 'SUPPLIER',
        'INGREDIENT', 'PRODUCT', 'PURCHASE', 'STOCK_MINIMUM', 'SESSION')),
    -- só o login recusado não tem autor
    CONSTRAINT audit_log_user_ck CHECK (user_id IS NOT NULL OR action = 'LOGIN_FAILED')
);

-- a tela lista do mais novo para o mais antigo, filtrando por período
CREATE INDEX audit_log_occurred_at_idx ON audit_log (occurred_at DESC);
-- "o que esta pessoa fez" e "histórico deste registro"
CREATE INDEX audit_log_user_id_idx ON audit_log (user_id, occurred_at DESC);
CREATE INDEX audit_log_entity_idx ON audit_log (entity_type, entity_id);

-- Relatório de vendas: pedidos concluídos de uma unidade num período, pela data de
-- conclusão. Índice parcial (WHERE): só entram os concluídos, que são os únicos que o
-- relatório lê, então o índice fica menor que um índice da tabela toda.
CREATE INDEX orders_completed_idx ON orders (unit_id, closed_at) WHERE status = 'COMPLETED';

-- Custo médio: compras recebidas até uma data. Também parcial, só as recebidas.
CREATE INDEX purchases_received_idx ON purchases (closed_at) WHERE status = 'RECEIVED';
