# Plano de fases

Cada fase entrega backend, telas, testes e documentação juntos, num ou mais PRs. Uma fase só começa quando as decisões em aberto dela (em [`dominio.md`](dominio.md#em-aberto)) estiverem fechadas.

| Fase | Entrega | Requisitos | Status |
| --- | --- | --- | --- |
| F0 | Fundação: limpeza e `legacy/`, documentação e ADRs, Compose enxuto, CI, autenticação por cookie com três perfis, esqueleto do frontend com login | RF07 (parte) | Concluída |
| F1 | Unidades e vínculo de usuários; gestão de usuários; cadastros de categorias, fornecedores e ingredientes; tipo `Quantity` | RF01, RF07 | Concluída |
| F2 | Saldos por unidade, estoque mínimo, movimentações (entrada, perda, ajuste, transferência) e compras com recebimento | RF02 | Concluída |
| F3 | Cardápio com variações e ficha técnica; pedidos e baixa automática | RF04, RF05 | Concluída |
| F4 | Alerta de estoque baixo, relatórios (consumo, perdas, vendas), auditoria. Remove `legacy/` | RF03, RF06 | Concluída |
| F5 | Previsão de compras e resumo diário do estoque por e-mail | RF08 | Em revisão |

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

## F1: o que foi entregue

- Backend: módulos `units`, `users` e `catalog`; migração V2 com `units`, `user_units`, `categories`, `suppliers` e `ingredients`.
- Usuário conferido no banco a cada requisição, com perfil e unidades lidos de lá; desativar, mudar o perfil ou redefinir a senha corta o acesso na hora (ADR 009).
- Escopo por unidade: `CurrentUser` e `UnitService.requireAccess()`, prontos para a F2.
- Cadastros desativados em vez de apagados (ADR 010).
- Tabela de conversão `MeasureUnit`, tipo `Quantity` e `GET /api/measure-units` (ADR 011). Tipo `Cnpj` com o formato alfanumérico.
- Frontend: menu por perfil; telas de unidades, usuários, categorias, fornecedores, ingredientes e "Minha conta"; componentes de cadastro reaproveitáveis (`components/resource/`).
- Correção da F0: refresh recusado apaga os cookies, para o front não ficar preso entre `/login` e `/inicio`.
- RF01 parcial: a quantidade mínima do ingrediente é por unidade e chega com o saldo, na F2.

## F2: o que foi entregue

- Backend: módulos `stock` e `purchases`; migração V3 com `stock_balances`, `stock_movements`, `purchases` e `purchase_items`.
- Saldo e estoque mínimo por unidade, com lista de reposição (`belowMinimum=true`).
- Perdas (desperdício e descarte), ajuste por contagem física e transferência entre unidades (dois movimentos ligados).
- Compras com ciclo pendente → recebida ou cancelada; receber dá entrada de todos os itens na mesma transação.
- Saldo com lock pessimista e ordem fixa de locks (ADR 012), com teste de concorrência.
- Tipos novos: `Money` (centavos), `IngredientSummary` (conversão para a medida base), `QuantityRequest`.
- `GET /api/units/transfer-destinations`, para o gerente escolher o destino de uma transferência.
- Frontend: telas de Estoque, Movimentações e Compras; seletor de unidade; diálogo de confirmação.
- RF01 completo (quantidade mínima por unidade). RF02 completo, menos a saída por pedido, que chega com a F3.

## F3: o que foi entregue

- Backend: módulos `menu` e `orders`; migração V4 com `products`, `product_variants`, `recipe_items`, `orders` e `order_items`, e `order_id` em `stock_movements`.
- Cardápio com variações (preço e ficha em cada uma), salvo inteiro num formulário; variação sai do cardápio sem ser apagada.
- Pedidos com ciclo recebido → em preparo → concluído, ou cancelado; preço do momento em cada item.
- Baixa automática pela ficha quando o pedido vai para o preparo, um movimento por ingrediente, com lock no pedido e nos saldos (teste de concorrência).
- Estorno por movimento inverso `ORDER_REVERSAL`, ou descarte como desperdício, no cancelamento em preparo (ADR 013).
- Consumo por pedido pode deixar o saldo negativo, com o alerta "Precisa de ajuste"; entradas sempre passam.
- Frontend: telas de Cardápio e Pedidos; selo de ajuste no Estoque; estorno e código do pedido nas Movimentações.
- Correção de teste: `UnitControllerTest` não apaga mais todas as unidades (quebrava quando os testes de concorrência commitavam dados antes dele).
- RF04 e RF05 completos; RF02 completo (a saída por pedido chegou).

## F4: o que foi entregue

- `legacy/` saiu do repositório (fica no histórico do git), com as menções no README, no `AGENTS.md` e no `.gitignore`.
- Backend: módulos `alerts`, `reports` e `audit`; `shared.audit` (`AuditEvent`) e `shared.time` (`Clock` com o fuso da pizzaria e `DateRange`); migração V5 com `audit_log` e índices parciais para os relatórios.
- Alerta de estoque calculado na hora: abaixo do mínimo e saldo negativo, nas unidades de cada um, com contador (ADR 014).
- Relatórios de consumo (baixas menos estornos), perdas (desperdício e descarte separados) e vendas (pedidos concluídos, faturamento, ticket médio, ranking), com custo médio ponderado das compras recebidas.
- Auditoria por evento do Spring, na mesma transação: cadastros, unidades, usuários, senhas (sem a senha), cardápio, compras, estoque mínimo e login certo e recusado. Só o que mudou, com antes e depois.
- Frontend: painel de alertas no Início, contador no menu Estoque, telas de Relatórios e Auditoria, filtro de período nas Movimentações.
- `OpenApiConfig`: os sufixos `*Report`, `*Line` e `*Change` também saem com campos obrigatórios.
- Correção de teste: `AuthRefreshTest` apaga a auditoria antes dos usuários (chave estrangeira nova).
- RF03 e RF06 completos.

## F5: o que foi entregue

- Backend: módulos `forecast` e `notifications`; migração V6 com `stock_summary_deliveries`, a preferência `stock_summary_enabled` em `users` e um índice parcial para o primeiro uso de cada ingrediente.
- Previsão de compras por unidade: média de 28 dias, mínimo, saldo e compras pendentes, com custo estimado (ADR 015).
- Resumo diário do estoque por e-mail para admins e gerentes, um por pessoa e por dia, com nova tentativa em caso de falha.
- Envio por SMTP, configurável por variáveis de ambiente e desligado por padrão; Mailpit no Docker Compose para desenvolvimento.
- Frontend: tela de Previsão, compra aberta já preenchida e a opção do resumo em "Minha conta".
- RF08 completo.
