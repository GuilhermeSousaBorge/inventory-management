# Arquitetura

Monolito em camadas, num repositório com dois projetos: `backend/` (Spring Boot) e `frontend/` (Next.js). O motivo de cada escolha está em [`adr/`](adr/).

## Repositório

```text
backend/            API Spring Boot
frontend/           App Next.js
docs/               esta documentação
legacy/             código antigo, só referência (sai ao fim da Fase 4)
docker-compose.yml  Postgres de desenvolvimento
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
| `shared` | F0 | Erros, `PageResponse`, tipos de valor (`Email`, depois `Quantity` e `Money`), OpenAPI |
| `auth` | F0 | Login, refresh, logout, usuário logado, segurança |
| `units`, `users`, `catalog` | F1 | Unidades, gestão de usuários, ingredientes, categorias, fornecedores |
| `stock`, `purchases` | F2 | Saldos, movimentações, compras |
| `menu`, `orders` | F3 | Produtos, variações, ficha técnica, pedidos |
| `alerts`, `reports`, `audit` | F4 | Estoque baixo, relatórios, auditoria |

Um módulo só chama outro pelo Service público dele, nunca pelo Repository.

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
- `size` padrão 20, máximo 100.
- Datas ISO 8601 com fuso; dinheiro em centavos (`priceCents`); enums como texto.
- A documentação interativa fica em `http://localhost:8080/swagger-ui` (só em dev).

## Autenticação

Toda a sessão vive em cookies HttpOnly (ADR 004). O JavaScript nunca vê token.

| Cookie | Conteúdo | Validade | Path |
| --- | --- | --- | --- |
| `access_token` | JWT (id do usuário e perfil) | 15 min | `/` |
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

## Frontend

Next.js 16 (App Router), React 19, TypeScript, Tailwind 4, shadcn/ui, TanStack Query, react-hook-form + zod, Biome, Vitest.

```text
src/app/(public)/       login
src/app/(app)/          área logada (layout com o usuário e o botão de sair)
src/features/<x>/       api.ts, hooks.ts, schemas.ts, components/
src/components/ui/      shadcn
src/lib/api/            cliente HTTP, ApiError e tipos gerados do OpenAPI
src/proxy.ts            manda para /login quem não tem sessão
tests/                  Vitest
```

- O navegador só chama `/api/*`; o `next.config.ts` repassa ao backend (`API_INTERNAL_URL`).
- O cliente (`src/lib/api/client.ts`) envia o `X-XSRF-TOKEN`, e em 401 renova a sessão uma vez e repete a chamada.
- Tipos da API vêm de `src/lib/api/schema.d.ts`, gerado por `npm run api:types` com o backend rodando. Nunca escritos à mão.
- Esconder botão por perfil é conveniência; quem garante o acesso é o backend.
