# Plano de fases

Cada fase entrega backend, telas, testes e documentação juntos, num ou mais PRs. Uma fase só começa quando as decisões em aberto dela (em [`dominio.md`](dominio.md#em-aberto)) estiverem fechadas.

| Fase | Entrega | Requisitos | Status |
| --- | --- | --- | --- |
| F0 | Fundação: limpeza e `legacy/`, documentação e ADRs, Compose enxuto, CI, autenticação por cookie com três perfis, esqueleto do frontend com login | RF07 (parte) | Em revisão |
| F1 | Unidades e vínculo de usuários; gestão de usuários; cadastros de categorias, fornecedores e ingredientes; tipo `Quantity` | RF01, RF07 | A planejar |
| F2 | Saldos por unidade, estoque mínimo, movimentações (entrada, perda, ajuste, transferência) e compras com recebimento | RF02 | A planejar |
| F3 | Cardápio com variações e ficha técnica; pedidos e baixa automática | RF04, RF05 | A planejar |
| F4 | Alerta de estoque baixo, relatórios (consumo, perdas, vendas), auditoria. Remove `legacy/` | RF03, RF06 | A planejar |
| F5 | Previsão de compras e notificação externa (e-mail/WhatsApp) | RF08 | A planejar |

## Requisitos originais

| Código | Requisito |
| --- | --- |
| RF01 | Cadastro de ingredientes (nome, unidade, quantidade mínima, categoria) |
| RF02 | Entrada e saída de estoque (compras e consumo por pedido) |
| RF03 | Alerta de estoque baixo |
| RF04 | Ficha técnica das pizzas (ingredientes e quantidade por tamanho) |
| RF05 | Baixa automática ao registrar pedido |
| RF06 | Histórico e relatórios (movimentações por período, desperdício) |
| RF07 | Controle de acesso por perfil (admin, gerente, atendente) |
| RF08 | Previsão de compras com base no consumo |

## F0: o que foi entregue

- Código antigo em `legacy/`, com aviso de que é só referência.
- `docs/` com arquitetura, domínio, plano de fases e ADRs 001 a 008.
- Backend novo: módulo `shared` (ProblemDetail, `PageResponse`, `Email`, OpenAPI) e módulo `auth` (login, refresh rotativo, logout, `/api/me`, CSRF, admin de dev). Migração V1 com `users` e `refresh_tokens`.
- Frontend novo: login, área logada com nome e perfil, saída, refresh automático, tipos gerados do OpenAPI.
- Docker Compose só com Postgres; `.env.example`; CI com testes, lint, checagem de tipos e build.
