# Ambiente

## Variáveis de ambiente

Todas ficam em `.env.example`, que é versionado. Cada pessoa copia para `.env` (ignorado pelo git) e ajusta.

```bash
cp .env.example .env
```

| Variável | Quem usa | Para quê |
| --- | --- | --- |
| `DB_*` | Compose e backend | Conexão com o Postgres |
| `SPRING_PROFILES_ACTIVE` | Backend | Perfil do Spring (`dev` ou `prod`) |
| `JWT_SECRET` | Backend | Chave que assina o access token. Mínimo 32 caracteres |
| `JWT_ACCESS_TTL`, `JWT_REFRESH_TTL` | Backend | Validade dos tokens, no formato ISO 8601 (`PT15M` = 15 minutos, `P30D` = 30 dias) |
| `COOKIE_SECURE` | Backend | `false` só em dev (http). Em produção `true`, para o cookie só trafegar em https |
| `APP_TIME_ZONE` | Backend | Fuso da pizzaria (padrão `America/Sao_Paulo`): define onde começa e termina um dia nos relatórios e na auditoria |
| `NOTIFICATIONS_ENABLED` | Backend | Liga o resumo diário por e-mail. Sem a variável, fica desligado |
| `STOCK_SUMMARY_CRON` | Backend | Quando enviar (cron do Spring, com segundos), no fuso de `APP_TIME_ZONE` |
| `APP_PUBLIC_URL` | Backend | Endereço do frontend, para os links do e-mail |
| `MAIL_FROM`, `SMTP_*` | Backend (e a porta, no Compose) | Remetente e servidor de e-mail ([previsao-e-avisos.md](previsao-e-avisos.md#enviar-de-verdade-gmail)) |
| `SEED_ADMIN_PASSWORD` | Backend (dev) | Senha do admin criado automaticamente em dev |
| `API_INTERNAL_URL` | Frontend | Para onde o Next repassa `/api/*` |

**Por que assim:** segredo nunca vai para o repositório. O legado tinha senha do banco e chave do JWT dentro do `application.yaml`; qualquer pessoa com acesso ao código conseguia forjar um login.

**Como o backend lê o `.env`:** a linha `spring.config.import: optional:file:../.env[.properties]` no `application.yaml` faz o Spring ler o arquivo como se fosse um `.properties`. O `optional:` evita erro quando o arquivo não existe (no CI, por exemplo).

## Docker Compose

`docker-compose.yml` sobe o Postgres (ADR 006) e o Mailpit, um servidor de e-mail falso que mostra as mensagens em `http://localhost:8025` (ADR 015). Backend e frontend rodam direto na máquina, o que é mais rápido para desenvolver.

```bash
docker compose up -d     # sobe
docker compose down      # para (os dados ficam no volume pgdata)
docker compose down -v   # para e apaga os dados
```

O `healthcheck` faz o Compose saber quando o banco está pronto para receber conexões.

## Perfis do Spring

Um perfil é um conjunto de configurações que só vale quando está ativo. O `application.yaml` vale sempre; o `application-<perfil>.yaml` sobrescreve por cima.

| Arquivo | Quando vale | O que muda |
| --- | --- | --- |
| `application.yaml` | Sempre | Banco, JWT, cookie, OpenAPI, health |
| `application-dev.yaml` | Perfil `dev` (padrão) | Mostra o SQL no log; cria o admin de dev (`DevSeed`) |
| `application-prod.yaml` | Perfil `prod` | Desliga o Swagger; logs em JSON |
| `src/test/resources/application-test.yaml` | Testes (`@ActiveProfiles("test")`) | Valores fixos para os testes não dependerem do `.env` |

## CI

`.github/workflows/ci.yml` roda em todo PR e em todo push na `main`:

- **Backend:** `./mvnw verify`, que compila e roda todos os testes. O Testcontainers usa o Docker que já existe no runner do GitHub.
- **Frontend:** `npm ci`, lint (Biome), checagem de tipos (`tsc`), testes (Vitest) e build.

Não há deploy automático por enquanto (ADR 006).
