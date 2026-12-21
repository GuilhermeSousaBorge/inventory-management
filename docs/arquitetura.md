# Arquitetura

Monolito em camadas, num repositório com dois projetos: `backend/` (Spring Boot) e `frontend/` (Next.js). O motivo de cada escolha está em [`adr/`](adr/).

## Repositório

```text
backend/            API Spring Boot
frontend/           App Next.js
docs/               esta documentação
docker-compose.yml  Postgres e Mailpit (e-mail falso) de desenvolvimento
.env.example        todas as variáveis de ambiente
AGENTS.md           regras para assistentes de IA
```

## Backend

Java 21, Spring Boot 4.1, Spring Data JPA, Flyway, PostgreSQL 16, Spring Security (resource server JWT), springdoc.

Fluxo de toda requisição: `Controller → Service → Repository`.

| Camada | Faz | Não faz |
| --- | --- | --- |
| Controller | Rotas, `@Valid`, status HTTP, cookies | Regra de negócio |
| Service | Regras de negócio, checagem de perfil e de unidade, `@Transactional`, converte entidade em DTO | Conhecer HTTP |
| Entidade | Regras de estado (`order.start()`, `user.deactivate()`) | Ter setters públicos |
| Repository | Consultas (Spring Data) | Regra de negócio |

Pacotes (`br.com.easyinventory.<modulo>`), cada um com seus controllers, services, entidades, repositórios e DTOs lado a lado:

| Módulo | Fase | Conteúdo |
| --- | --- | --- |
| `shared` | F0 | Erros, `PageResponse`, busca, tipos de valor (`Email`, `Cnpj`, `MeasureUnit`, `Quantity`, depois `Money`), `Role` e `CurrentUser`, OpenAPI; na F4, `AuditEvent` e o período em dias (`DateRange`, `Clock` com o fuso) |
| `auth` | F0 | Login, refresh, logout, CSRF, segurança e a montagem do `CurrentUser` a cada requisição |
| `units` | F1 | Unidades e o escopo por unidade (`requireAccess`) |
| `users` | F1 | Entidade `User`, vínculo com unidades, gestão de usuários, `/api/me` |
| `catalog` | F1 | Categorias, fornecedores, ingredientes e a tabela de medidas |
| `stock`, `purchases` | F2 | Saldos, movimentações, compras |
| `menu`, `orders` | F3 | Produtos, variações, ficha técnica, pedidos |
| `alerts`, `reports`, `audit` | F4 | Alerta de estoque (calculado na hora), relatórios de consumo, perdas e vendas, auditoria por evento |
| `forecast`, `notifications` | F5 | Previsão de compras (calculada na hora); resumo diário do estoque por e-mail, com agendamento |

Um módulo só chama outro pelo Service público dele, nunca pelo Repository. Quando a chamada criaria um ciclo (users avisar o auth, que já depende de users), o módulo publica um evento do Spring e o outro reage.

Dependências atuais: `auth → users → units`; `stock → catalog, units, users`; `purchases → stock, catalog, units, users`; `menu → catalog`; `orders → menu, stock, units, users`; `alerts → stock, units`; `reports → stock, purchases, orders, catalog, units`; `audit → users, units`; `forecast → stock, purchases, catalog, units`; `notifications → alerts, users`; todos dependem de `shared`. Ninguém depende de `audit`: os services publicam um `AuditEvent` (pacote `shared.audit`) e o `audit` grava na mesma transação (ADR 014). `catalog` só depende de `shared`. O `stock` não conhece pedidos: recebe do `orders` só o id do pedido e as quantidades (`OrderEntry`).

Para não depender das entidades de outro módulo, `stock`, `purchases`, `menu` e `orders` guardam só os ids (de unidade, ingrediente, fornecedor e usuário) e pedem os nomes em lote aos services (`IngredientService.summaries`, `UnitService.summaries`...). A única exceção é a consulta da tela de estoque, que faz um `LEFT JOIN` de leitura com `ingredients` e `categories` porque busca, filtro e paginação precisam acontecer juntos no banco.

### Regras de código

- **SOLID onde paga:** uma responsabilidade por camada; interface só nas bordas externas; aberto/fechado só com variação real.
- **Object Calisthenics (3 regras):** primitivos com significado viram tipos; sem `else`, com cláusulas de guarda; entidades sem setters.
- **Desempenho e segurança:** entidade nunca sai do Service; `spring.jpa.open-in-view=false`; `@Transactional(readOnly = true)` em leitura; `@EntityGraph` ou `JOIN FETCH` contra N+1; listas sempre paginadas; alteração de saldo com lock pessimista.
- **Testes:** teste de unidade para regra de entidade e tipo de valor; teste de integração (Testcontainers, Postgres de verdade) para cada regra de negócio e de acesso.
- **Banco:** só o Flyway muda o schema (`ddl-auto=validate`). Ids UUID gerados pela aplicação; datas `timestamptz`; enums como texto com `CHECK`.

### Padrão da API

| Caso | Formato |
| --- | --- |
| Um recurso | O próprio DTO (`record`), sem envelope |
| Lista | `PageResponse<T>`: `content`, `page` (começa em 0), `size`, `totalElements`, `totalPages` |
| Erro | `ProblemDetail` (RFC 9457) + `code` estável + `errors` por campo |

- Rotas em `/api/...`, nomes no plural (`/api/units`).
- `size` padrão 20, máximo 100. Listas de cadastro aceitam `search` e `active`.
- Desativar e reativar: `POST /api/x/{id}/deactivate` e `/activate`. Não há `DELETE` (ADR 010).
- Listas sem paginação: `GET /api/measure-units`, que é fixa e tem 5 itens, e os relatórios (`/api/reports/*`), que têm no máximo uma linha por ingrediente ou variação e precisam da lista inteira para os totais.
- Filtros por período em dias (`from`, `to` como `2026-12-01`, os dois incluídos) usam o fuso da pizzaria (`app.time-zone`); no máximo 366 dias, padrão os últimos 30.
- Datas ISO 8601 com fuso; dinheiro em centavos (`priceCents`); enums como texto.
- Estoque é sempre de uma unidade, então as rotas ficam embaixo dela: `/api/units/{unitId}/stock` e `/api/units/{unitId}/movements`. Compras e pedidos ficam em `/api/purchases` e `/api/orders`, com a unidade como filtro, porque o admin lista os de todas as lojas. O cardápio fica em `/api/products` (é um só para todas as unidades).
- A previsão de compras também é de uma unidade: `/api/units/{unitId}/purchase-forecast?days=7`. Não é paginada, pelo mesmo motivo dos relatórios (no máximo uma linha por ingrediente, e a tela agrupa a lista inteira por fornecedor).
- A documentação interativa fica em `http://localhost:8080/swagger-ui` (só em dev).

## Autenticação

Toda a sessão vive em cookies HttpOnly (ADR 004). O JavaScript nunca vê token.

| Cookie | Conteúdo | Validade | Path |
| --- | --- | --- | --- |
| `access_token` | JWT só com o id do usuário | 15 min | `/` |
| `refresh_token` | Opaco, hash no banco, rotativo | 30 dias | `/api/auth` |
| `has_session` | `1`, sem segredo; usado só pelo `proxy.ts` | 30 dias | `/` |
| `XSRF-TOKEN` | Token CSRF, legível pelo JS | sessão | `/` |

| Endpoint | Faz |
| --- | --- |
| `GET /api/auth/csrf` | Grava o `XSRF-TOKEN` |
| `POST /api/auth/login` | Grava os cookies e devolve o usuário |
| `POST /api/auth/refresh` | Troca o refresh por um novo e renova o access |
| `POST /api/auth/logout` | Revoga o refresh e apaga os cookies |
| `GET /api/me` | Usuário logado |
| `PUT /api/me/password` | Troca da própria senha |
| `PUT /api/me/notifications` | Liga ou desliga o resumo do estoque por e-mail |

A cada requisição o backend valida o JWT e busca o usuário no banco: perfil e unidades vêm de lá, e usuário inativo recebe 401 na hora (ADR 009).

## Frontend

Next.js 16 (App Router), React 19, TypeScript, Tailwind 4, shadcn/ui, TanStack Query, react-hook-form + zod, Biome, Vitest.

```text
src/app/(public)/       login
src/app/(app)/          área logada (layout com o usuário e o botão de sair)
src/features/<x>/       api.ts, hooks.ts, schemas.ts, components/
src/components/ui/      shadcn
src/components/resource/ peças das telas de cadastro (tabela, busca, paginação, formulário)
src/lib/api/            cliente HTTP, ApiError e tipos gerados do OpenAPI
src/proxy.ts            manda para /login quem não tem sessão
tests/                  Vitest
```

- O navegador só chama `/api/*`; o `next.config.ts` repassa ao backend (`API_INTERNAL_URL`).
- O cliente (`src/lib/api/client.ts`) envia o `X-XSRF-TOKEN`, e em 401 renova a sessão uma vez e repete a chamada.
- Tipos da API vêm de `src/lib/api/schema.d.ts`, gerado por `npm run api:types` com o backend rodando. Nunca escritos à mão.
- Esconder botão por perfil é conveniência (`features/auth/permissions.ts`); quem garante o acesso é o backend.
